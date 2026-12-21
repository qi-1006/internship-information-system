package dev.campus;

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

import dev.campus.service.Accounts;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ApplicationArguments;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;

@Service @RequiredArgsConstructor
public class Bootstrap implements ApplicationRunner {
    private final JdbcTemplate db;
    private final Environment env;
    private final Accounts accounts;
    private final UserMapper users;
    private final CategoryMapper categories;
    private final CompanyMapper companies;
    private final JobMapper jobs;
    private final ObjectMapper json;

    public record Sample(List<String> categories,List<Job> jobs){}

    public void run(ApplicationArguments args) throws Exception {
        if(!env.matchesProfiles("demo")){
            check(env.getRequiredProperty("campus.secret").length()>=32,"JWT_SECRET 至少需要 32 个字符");
            if(users.selectCount(null)==0)accounts.create(new Accounts.Credentials("admin",env.getRequiredProperty("ADMIN_PASSWORD"),"管理员",null),"ADMIN");
            return;
        }
        String ddl=new ClassPathResource("internship_system.sql").getContentAsString(StandardCharsets.UTF_8)
            .replaceAll("(?m)^--.*|SET NAMES utf8mb4;| ENGINE=InnoDB DEFAULT CHARSET=utf8mb4| UNSIGNED","");
        for(String sql:ddl.split(";"))if(!sql.isBlank())db.execute(sql);
        var sample=json.readValue(new ClassPathResource("demo.json").getInputStream(),Sample.class);
        for(String name:sample.categories()){
            Category c=new Category();
            c.name=name;
            categories.insert(c);
        }
        accounts.create(new Accounts.Credentials("admin","Campus123","平台管理员",null),"ADMIN");
        accounts.create(new Accounts.Credentials("student","Campus123","林小满",null),"STUDENT");
        Map<String,Long> owners=new LinkedHashMap<>();
        int i=0;
        for(Job job:sample.jobs()){
            if(!owners.containsKey(job.companyName)){
                String username=owners.isEmpty()?"company":"company"+(owners.size()+1);
                User user=accounts.create(new Accounts.Credentials(username,"Campus123",job.companyName,job.companyName),"ENTERPRISE");
                owners.put(job.companyName,companies.selectOne(new QueryWrapper<Company>().eq("user_id",user.id)).id);
            }
            job.enterpriseId=owners.get(job.companyName);
            job.deadline=today().plusDays(20+i);
            job.status=i==12?"PENDING":"PUBLISHED";
            if(i<12)job.publishedAt=LocalDateTime.now().minusHours(i*3L);
            jobs.insert(job);
            i++;
        }
    }
}
