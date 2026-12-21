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
public class Submissions {
    private final FavoriteMapper favorites;
    private final ApplicationMapper applications;
    private final JobMapper postings;
    private final UserMapper users;
    private final Jobs jobs;
    private final Audit audit;

    public List<Job> favorites(User actor){
        var rows=favorites.selectList(new QueryWrapper<Favorite>().eq("student_id",actor.id).orderByDesc("id"));
        List<Job> result=new ArrayList<>();
        for(var row:rows){
            try { result.add(jobs.active(row.jobId,false)); }
            catch(org.springframework.web.server.ResponseStatusException ex){
                Job expired=new Job();
                expired.id=row.jobId;
                expired.title="该岗位已失效";
                expired.status="OFFLINE";
                result.add(expired);
            }
        }
        return result;
    }

    @Transactional
    public void favorite(User actor,Long id,boolean add){
        var q=new QueryWrapper<Favorite>().eq("student_id",actor.id).eq("job_id",id);
        if(!add){favorites.delete(q);return;}
        jobs.active(id,true);
        if(!favorites.exists(q)){
            var row=new Favorite();
            row.jobId=id;
            row.studentId=actor.id;
            favorites.insert(row);
        }
    }

    public record Apply(Long jobId,String contactPhone,String selfIntroduction){}
    public record Update(Integer version,String status,String enterpriseRemark){}
    public record Item(Application application,String title,String studentName){}

    @Transactional
    public void submit(User actor,Apply data){
        check(data.contactPhone!=null&&data.contactPhone.matches("1[3-9][0-9]{9}")&&present(data.selfIntroduction),"请填写有效手机号和自我介绍");
        jobs.active(found(data.jobId),true);
        var row=applications.selectOne(new QueryWrapper<Application>().eq("student_id",actor.id).eq("job_id",data.jobId).last("FOR UPDATE"));
        String before=null;
        if(row==null){
            row=new Application();
            row.studentId=actor.id;
            row.jobId=data.jobId;
            row.contactPhone=data.contactPhone;
            row.selfIntroduction=data.selfIntroduction;
            applications.insert(row);
        }else{
            before=row.status;
            check("WITHDRAWN".equals(before),"该岗位已申请");
            changed(applications.update(guard(row,row.version).set("status","PENDING").set("contact_phone",data.contactPhone)
                .set("self_introduction",data.selfIntroduction).set("enterprise_remark",null).set("submitted_at",LocalDateTime.now())));
        }
        audit.log(actor.id,"APPLY","APPLICATION",row.id,before,"PENDING");
    }

    private UpdateWrapper<Application> guard(Application a,Integer version){
        return new UpdateWrapper<Application>().eq("id",a.id).eq("status",a.status).eq("version",version).setSql("version=version+1");
    }

    public List<Item> list(User actor){
        var q=new QueryWrapper<Application>().orderByDesc("submitted_at");
        boolean student="STUDENT".equals(actor.role);
        if(student)q.eq("student_id",actor.id);
        else{
            var ids=postings.selectList(new QueryWrapper<Job>().eq("enterprise_id",jobs.own(actor).id)).stream().map(j->j.id).toList();
            if(ids.isEmpty())return List.of();
            q.in("job_id",ids).ne("status","WITHDRAWN");
        }
        return applications.selectList(q).stream().map(a->{
            if(student)a.enterpriseRemark=null;
            var j=postings.selectById(a.jobId);
            var u=users.selectById(a.studentId);
            return new Item(a,j==null?"岗位已删除":j.title,u==null?"已注销":u.realName);
        }).toList();
    }

    @Transactional
    public void decide(User actor,Long id,Update data){
        var a=found(applications.selectById(id));
        var update=guard(a,data.version);
        String next=data.status;
        if("STUDENT".equals(actor.role)){
            allow(actor.id.equals(a.studentId));
            check("PENDING".equals(a.status),"仅待处理申请可撤回");
            next="WITHDRAWN";
        }else{
            allow(jobs.own(actor).id.equals(found(postings.selectById(a.jobId)).enterpriseId));
            check(present(next)&&(("PENDING".equals(a.status)&&"REVIEWING".equals(next))||
                ("REVIEWING".equals(a.status)&&Set.of("ACCEPTED","REJECTED").contains(next))),"无效的状态变更");
            update.set("enterprise_remark",data.enterpriseRemark);
        }
        changed(applications.update(update.set("status",next)));
        audit.log(actor.id,"DECIDE","APPLICATION",id,a.status,next);
    }
}
