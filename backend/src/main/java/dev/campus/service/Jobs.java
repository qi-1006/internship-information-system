package dev.campus.service;

import dev.campus.entity.*;
import dev.campus.mapper.*;
import static dev.campus.service.Rules.*;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.*;
import java.time.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service @RequiredArgsConstructor
public class Jobs {
    private final JobMapper jobs;
    private final CompanyMapper companies;
    private final CategoryMapper categories;
    private final UserMapper users;
    private final Audit audit;

    public Company own(User actor){
        return found(companies.selectOne(new QueryWrapper<Company>().eq("user_id",actor.id)));
    }

    public record Filter(String keyword,String city,Long categoryId,String status,String sort,Integer page,Integer size){}
    public Page<Job> list(User actor,Filter f){
        var q=new QueryWrapper<Job>();
        if(actor==null){
            q.eq("status","PUBLISHED").ge("deadline",today())
             .inSql("enterprise_id","SELECT e.id FROM enterprise_profile e JOIN sys_user u ON u.id=e.user_id WHERE u.status='ENABLED' AND u.is_deleted=0")
             .inSql("category_id","SELECT id FROM job_category WHERE status='ENABLED' AND is_deleted=0");
        }else{
            if("ENTERPRISE".equals(actor.role))q.eq("enterprise_id",own(actor).id);
            if(present(f.status))q.eq("status",f.status);
        }
        if(present(f.keyword)){
            List<Long> ids=companies.selectList(new QueryWrapper<Company>().like("company_name",f.keyword)).stream().map(c->c.id).toList();
            q.and(w->{w.like("title",f.keyword); if(!ids.isEmpty())w.or().in("enterprise_id",ids);});
        }
        if(present(f.city))q.eq("city",f.city);
        if(f.categoryId!=null)q.eq("category_id",f.categoryId);
        if("salary".equals(f.sort))q.orderByDesc("salary_max");
        q.orderByDesc(actor==null?"published_at":"updated_at","id");
        var page=jobs.selectPage(new Page<>(Math.max(1,f.page==null?1:f.page),Math.min(100,Math.max(1,f.size==null?12:f.size))),q);
        var rows=page.getRecords();
        if(!rows.isEmpty()){
            var names=new HashMap<Long,String>();
            companies.selectByIds(rows.stream().map(j->j.enterpriseId).distinct().toList()).forEach(c->names.put(c.id,c.companyName));
            for(Job j:rows){j.companyName=names.get(j.enterpriseId);if(actor==null)j.auditComment=null;}
        }
        return page;
    }

    public Job active(Long id,boolean lock) {
        var query=new QueryWrapper<Job>().eq("id",id).eq("status","PUBLISHED").ge("deadline",today());
        if(lock)query.last("FOR UPDATE");
        var j=found(jobs.selectOne(query));
        var c=found(companies.selectById(j.enterpriseId));
        check("ENABLED".equals(found(users.selectById(c.userId)).status)&&
            "ENABLED".equals(found(categories.selectById(j.categoryId)).status),"岗位暂不可用");
        j.companyName=c.companyName;
        j.auditComment=null;
        return j;
    }

    public Job detail(Long id){
        var job=active(id,false);
        jobs.update(new UpdateWrapper<Job>().eq("id",id).setSql("view_count=view_count+1, updated_at=updated_at"));
        job.viewCount++;
        return job;
    }

    private Job owned(User actor,Long id){
        Job j=found(jobs.selectById(id));
        allow("ADMIN".equals(actor.role)||own(actor).id.equals(j.enterpriseId));
        return j;
    }

    private UpdateWrapper<Job> guard(Job j,Integer version){
        check(version!=null,"需要版本号");
        return new UpdateWrapper<Job>().eq("id",j.id).eq("version",version)
            .eq("status",j.status).setSql("version=version+1");
    }

    @Transactional
    public Job save(User actor,Long id,Job input){
        check(present(input.title),"请填写岗位名称");
        check((input.salaryMin==null&&input.salaryMax==null)||(input.salaryMin!=null&&input.salaryMax!=null
           &&input.salaryMin.signum()>=0&&input.salaryMax.compareTo(input.salaryMin)>=0),"请检查日薪范围");
        if(input.categoryId!=null)found(categories.selectById(input.categoryId));
        Job j;
        if(id==null){
            j=new Job();
            j.enterpriseId="ADMIN".equals(actor.role)?found(companies.selectById(found(input.enterpriseId))).id:own(actor).id;
            j.title=input.title;
            jobs.insert(j);
            j=found(jobs.selectById(j.id));
        }else j=owned(actor,id);
        check(Set.of("DRAFT","REJECTED","OFFLINE").contains(j.status),"请先下架或等待审核完成");
        changed(jobs.update(guard(j,id==null?j.version:input.version)
            .set("title",input.title.trim()).set("category_id",input.categoryId).set("city",input.city)
            .set("salary_min",input.salaryMin).set("salary_max",input.salaryMax).set("education",input.education)
            .set("major",input.major).set("work_type",input.workType).set("description",input.description)
            .set("requirements",input.requirements).set("benefits",input.benefits).set("cover_url",input.coverUrl)
            .set("deadline",input.deadline).set("status","DRAFT").set("audit_comment",null)));
        audit.log(actor.id,"SAVE","JOB",j.id,j.status,"DRAFT");
        return jobs.selectById(j.id);
    }

    public record Decision(Integer version,String reason){}
    @Transactional
    public void change(User actor,Long id,String action,Decision data){
        Job j=owned(actor,id);
        var update=guard(j,data.version);
        String next;
        switch(action){
            case "submit" -> {
                check("DRAFT".equals(j.status),"仅草稿可提交");
                check(j.categoryId!=null&&present(j.city)&&present(j.description)&&present(j.requirements)
                    &&j.deadline!=null&&!j.deadline.isBefore(today()),"请补齐分类、城市、职责、要求和有效截止日期");
                check("ENABLED".equals(found(categories.selectById(j.categoryId)).status),"分类已停用");
                next="PENDING";
            }
            case "approve","reject" -> {
                allow("ADMIN".equals(actor.role));
                check("PENDING".equals(j.status),"岗位已处理");
                if(action.equals("approve")){
                    check(!j.deadline.isBefore(today()),"岗位已过期");
                    next="PUBLISHED";
                    update.set("published_at",LocalDateTime.now());
                }else{
                    check(present(data.reason),"请输入驳回原因");
                    update.set("audit_comment",data.reason);
                    next="REJECTED";
                }
            }
            case "offline" -> {
                check("PUBLISHED".equals(j.status),"仅上架岗位可下架");
                next="OFFLINE";
            }
            case "delete" -> {
                check(Set.of("DRAFT","OFFLINE","REJECTED").contains(j.status),"不可删除在审或上架岗位");
                update.set("is_deleted",1);
                next=j.status;
            }
            default -> throw new IllegalArgumentException();
        }
        changed(jobs.update(update.set("status",next)));
        audit.log(actor.id,action.toUpperCase(Locale.ROOT),"JOB",id,j.status,next);
    }
}
