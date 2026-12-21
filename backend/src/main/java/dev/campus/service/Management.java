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
public class Management {
    private final UserMapper users;
    private final JobMapper jobs;
    private final ApplicationMapper applications;
    private final CompanyMapper companies;
    private final EventMapper events;
    private final CategoryMapper categories;
    private final Accounts accounts;
    private final Audit audit;

    public Object dashboard(){
        return Map.of("users",users.selectCount(null),"students",users.selectCount(new QueryWrapper<User>().eq("role","STUDENT")),
            "companies",companies.selectCount(null),"jobs",jobs.selectCount(null),"pending",jobs.selectCount(new QueryWrapper<Job>().eq("status","PENDING")),
            "applications",applications.selectCount(null),"counts",jobs.selectMaps(new QueryWrapper<Job>()
                .select("category_id AS cid","count(*) AS total").groupBy("category_id")));
    }
    public Object users(){return users.selectList(new QueryWrapper<User>().orderByDesc("id"));}
    public Object companies(){return companies.selectList(null);}
    public Object logs(){return events.selectPage(new Page<>(1,100),new QueryWrapper<Event>().orderByDesc("id")).getRecords();}
    public Company publicCompany(Long id){
        Company c=found(companies.selectById(id));
        c.contactName=null;
        c.contactPhone=null;
        c.userId=null;
        return c;
    }
    public void profile(Company own,Company data){
        check(present(data.companyName),"请输入公司名");
        data.id=own.id;
        data.userId=own.userId;
        data.createdAt=null;
        data.updatedAt=null;
        changed(companies.updateById(data));
    }

    @Transactional
    public void status(User actor,Long id,String value){
        allow(!actor.id.equals(id));
        check(present(value)&&Set.of("ENABLED","DISABLED").contains(value),"状态不正确");
        var u=found(users.selectById(id));
        changed(users.update(new UpdateWrapper<User>().eq("id",id).set("status",value)));
        accounts.revoke(id);
        audit.log(actor.id,"STATUS","USER",id,u.status,value);
    }

    public List<Category> categories(boolean all){
        return categories.selectList(new QueryWrapper<Category>().eq(!all,"status","ENABLED").orderByAsc("sort_order","id"));
    }

    public void save(Long id,Category data){
        check(present(data.name),"分类名称不能为空");
        var c=new Category();
        c.id=id;
        c.name=data.name.trim();
        c.sortOrder=data.sortOrder;
        c.status=data.status;
        changed(id==null?categories.insert(c):categories.updateById(c));
    }

    public void remove(Long id){
        check(!jobs.exists(new QueryWrapper<Job>().eq("category_id",id)),"该分类有关联岗位，请先停用分类");
        changed(categories.deleteById(id));
    }
}
