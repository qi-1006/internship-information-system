package dev.campus;

import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.ActiveProfiles;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class WorkflowTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    JsonNode call(String method,String path,String token,String data,int code)throws Exception {
        String body=mvc.perform(request(HttpMethod.valueOf(method),"/api/v1"+path)
            .header("Authorization","Bearer "+token).contentType("application/json").content(data))
            .andExpect(status().is(code)).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        return json.readTree(body);
    }

    String login(String username)throws Exception{
        return call("POST","/auth/login","","{\"username\":\""+username+"\",\"password\":\"Campus123\"}",200).get("token").asText();
    }

    @Test void authorization()throws Exception{
        String student=login("student");
        call("GET","/admin/users",student,"",403);
        call("GET","/enterprise/jobs",student,"",403);
        call("GET","/users/me","invalid","",401);
        assertFalse(call("GET","/users/me",student,"",200).has("passwordHash"));
        call("POST","/auth/logout",student,"",200);
        call("GET","/users/me",student,"",401);
    }

    @Test void workflow()throws Exception{
        String company=login("company"),other=login("company2"),admin=login("admin"),student=login("student");
        String data="""
        {"title":"Campus QA","categoryId":1,"city":"洛阳","description":"开发","requirements":"Java","deadline":"2099-01-01"}
        """;
        JsonNode job=call("POST","/enterprise/jobs",company,data,200);
        int id=job.get("id").asInt();
        String path="/enterprise/jobs/"+id;
        String first="{\"version\":1}";
        call("GET","/jobs/"+id,student,"",404);
        call("POST",path+"/submit",other,first,403);
        call("POST",path+"/submit",company,first,200);
        call("POST","/admin/jobs/"+id+"/approve",admin,first,409);
        call("POST","/admin/jobs/"+id+"/approve",admin,"{\"version\":2}",200);
        assertEquals(1,call("GET","/jobs?keyword=Campus",student,"",200).get("total").asInt());
        for(int i=0;i<2;i++)call("PUT","/favorites/"+id,student,"",200);
        assertEquals(1,call("GET","/favorites",student,"",200).size());
        String application="{\"jobId\":"+id+",\"contactPhone\":\"13800000000\",\"selfIntroduction\":\"QA\"}";
        call("POST","/applications",student,application,200);
        call("POST","/applications",student,application,400);
        String aid=call("GET","/applications",student,"",200).get(0).path("application").path("id").asText();
        call("PATCH","/applications/"+aid+"/withdraw",student,"{\"version\":0}",200);
        call("POST","/applications",student,application,200);
        String review="{\"version\":2,\"status\":\"REVIEWING\"}";
        call("PATCH","/enterprise/applications/"+aid,other,review,403);
        call("PATCH","/enterprise/applications/"+aid,company,review,200);
        call("PATCH","/enterprise/applications/"+aid,company,"{\"version\":3,\"status\":\"ACCEPTED\",\"enterpriseRemark\":\"internal\"}",200);
        JsonNode result=call("GET","/applications",student,"",200).get(0).path("application");
        assertEquals("ACCEPTED",result.path("status").asText());
        assertTrue(result.path("enterpriseRemark").isNull());
        call("POST",path+"/offline",company,"{\"version\":3}",200);
        call("POST","/applications",student,application,404);
    }
}
