package vn.neu.edu.social.common.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${app.upload-dir}")
    private String uploadDir;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path images = Paths.get(uploadDir).toAbsolutePath().normalize().resolve("images");
        String location = images.toUri().toString();
        if (!location.endsWith("/")) location += "/";
        registry.addResourceHandler("/uploads/images/**").addResourceLocations(location);

        // old (served the whole upload dir):
        // String location = Paths.get(uploadDir).toAbsolutePath().normalize().toUri().toString();
        // if (!location.endsWith("/")) location += "/";
        // registry.addResourceHandler("/uploads/**").addResourceLocations(location);
    }
}
