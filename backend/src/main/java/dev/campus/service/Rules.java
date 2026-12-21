package dev.campus.service;

import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.time.*;

public class Rules {
    public static void check(boolean ok,String reason) {
        if(!ok) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,reason);
    }
    public static void allow(boolean ok) {
        if(!ok) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"无权执行该操作");
    }
    public static void changed(int rows) {
        if(rows!=1) throw new ResponseStatusException(HttpStatus.CONFLICT,"数据已更新，请刷新后重试");
    }
    public static <T> T found(T value) {
        if(value==null) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"记录不存在或已失效");
        return value;
    }
    public static LocalDate today(){ return LocalDate.now(ZoneId.of("Asia/Shanghai")); }
    public static boolean present(String s){return s!=null&&!s.isBlank();}
}
