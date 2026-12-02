package com.byteforge.setorabackend.config;

import java.nio.file.Path;
import java.nio.file.Paths;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@ConditionalOnProperty(name = "setora.storage.type", havingValue = "local", matchIfMissing = true)
public class LocalStorageWebConfig implements WebMvcConfigurer {

    private final Path rootDir;

    public LocalStorageWebConfig(@Value("${setora.storage.local.root-dir:uploads}") String rootDir) {
        this.rootDir = Paths.get(rootDir).toAbsolutePath().normalize();
    }

    @Override
    public void addResourceHandlers(@NonNull ResourceHandlerRegistry registry) {
        registerSubfolder(registry, "businesses");
        registerSubfolder(registry, "user-avatars");
    }

    private void registerSubfolder(ResourceHandlerRegistry registry, String folder) {
        Path dir = rootDir.resolve(folder).normalize();
        String location = dir.toUri().toString();
        if (!location.endsWith("/")) {
            location += "/";
        }
        registry.addResourceHandler("/uploads/" + folder + "/**").addResourceLocations(location);
    }
}
