package com.ellifo.backend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class UploadResourceConfig implements WebMvcConfigurer {
  @Value("${app.uploads.resources-location:classpath:/uploads/}")
  private String resourcesLocation = "classpath:/uploads/";

  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry) {
    registry
        .addResourceHandler("/uploads/**")
        .addResourceLocations("file:uploads/", resourcesLocation, "classpath:/uploads/")
        .setCachePeriod(0)
        .resourceChain(false);
  }
}
