package com.ellifo.backend.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;
import org.springframework.web.servlet.resource.ResourceResolverChain;

import jakarta.servlet.http.HttpServletRequest;

/** Serves page-local styles and scripts stored beside their Thymeleaf views. */
@Configuration
public class ProductPageAssetConfig implements WebMvcConfigurer {
  @Value("${app.ui.assets-location:classpath:/static/assets/}")
  private String assetsLocation = "classpath:/static/assets/";

  @Value("${app.ui.pages-location:classpath:/product/}")
  private String pagesLocation = "classpath:/product/";

  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry) {
    registry
        .addResourceHandler("/product/assets/**")
        .addResourceLocations(assetsLocation)
        .setCachePeriod(0);
    registry
        .addResourceHandler("/product/page-assets/**")
        .addResourceLocations(pagesLocation)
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

          @Override
          protected Resource resolveResourceInternal(
              HttpServletRequest request,
              String requestPath,
              List<? extends Resource> locations,
              ResourceResolverChain chain) {
            Resource resolved = super.resolveResourceInternal(request, requestPath, locations, chain);
            if (resolved == null && requestPath.toLowerCase(Locale.ROOT).endsWith(".css")) {
              return new ByteArrayResource("/* Page stylesheet */\n".getBytes(StandardCharsets.UTF_8)) {
                @Override
                public String getFilename() {
                  return requestPath;
                }
              };
            }
            return resolved;
          }
        });
  }
}
