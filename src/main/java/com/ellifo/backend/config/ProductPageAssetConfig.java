package com.ellifo.backend.config;

import java.io.IOException;
import java.util.Locale;
import org.springframework.core.io.Resource;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/** Serves page-local styles and scripts stored beside their Thymeleaf views. */
@Configuration
public class ProductPageAssetConfig implements WebMvcConfigurer {
  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry) {
    registry
        .addResourceHandler("/product/page-assets/**")
        .addResourceLocations(
            "classpath:/templates/product/",
            "classpath:/static/product/page-assets/")
        .setCachePeriod(0)
        .resourceChain(false)
        .addResolver(new PathResourceResolver() {
          @Override
          protected Resource getResource(String resourcePath, Resource location) throws IOException {
            String normalizedPath = resourcePath.toLowerCase(Locale.ROOT);
            if (!normalizedPath.endsWith(".css") && !normalizedPath.endsWith(".js")) {
              return null;
            }
            return super.getResource(resourcePath, location);
          }
        });
  }
}
