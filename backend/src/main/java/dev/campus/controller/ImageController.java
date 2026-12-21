package dev.campus.controller;

import dev.campus.service.*;
import dev.campus.entity.*;
import static dev.campus.service.Rules.*;
import org.springframework.web.bind.annotation.*;
import lombok.RequiredArgsConstructor;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ImageController {
    private final Current current;
    private static final java.nio.file.Path DIR=java.nio.file.Path.of("uploads");

    @PostMapping("/images")
    Object upload(@RequestParam org.springframework.web.multipart.MultipartFile file) throws java.io.IOException {
        current.publisher();
        try(var stream=javax.imageio.ImageIO.createImageInputStream(file.getInputStream())){
            check(stream!=null,"无法读取图片");
            var readers=javax.imageio.ImageIO.getImageReaders(stream);
            check(readers.hasNext(),"请选择 PNG 或 JPEG 图片");
            var reader=readers.next();
            try {
                reader.setInput(stream);
                check(Set.of("JPEG","PNG").contains(reader.getFormatName().toUpperCase(Locale.ROOT))&&
                    reader.getWidth(0)<=3000&&reader.getHeight(0)<=3000,"支持 3000 像素以内的 PNG 和 JPEG");
                var name=UUID.randomUUID()+".png";
                java.nio.file.Files.createDirectories(DIR);
                javax.imageio.ImageIO.write(reader.read(0),"png",DIR.resolve(name).toFile());
                return Map.of("url","/api/v1/images/"+name);
            } finally {reader.dispose();}
        }
    }
    @GetMapping(value="/images/{name}",produces="image/png")
    org.springframework.core.io.Resource image(@PathVariable String name){
        check(name.matches("[a-f0-9-]{36}[.]png"),"图片名不合法");
        var file=new org.springframework.core.io.FileSystemResource(DIR.resolve(name));
        return found(file.exists()?file:null);
    }
}
