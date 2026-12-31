package com.ellifo.backend.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.servlet.config.annotation.ResourceChainRegistration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;

class ProductPageAssetConfigTest {

  @Test
  void addResourceHandlersRegistersPageAssetsPath() {
    ResourceHandlerRegistry registry = mock(ResourceHandlerRegistry.class);
    ResourceHandlerRegistration registration = mock(ResourceHandlerRegistration.class);
    ResourceChainRegistration chainRegistration = mock(ResourceChainRegistration.class);

    when(registry.addResourceHandler(anyString())).thenReturn(registration);
    when(registration.addResourceLocations(anyString())).thenReturn(registration);
    when(registration.setCachePeriod(anyInt())).thenReturn(registration);
    when(registration.resourceChain(anyBoolean())).thenReturn(chainRegistration);

    new ProductPageAssetConfig().addResourceHandlers(registry);

    verify(registry).addResourceHandler("/product/assets/**");
    verify(registry).addResourceHandler("/product/page-assets/**");
    verify(registration).addResourceLocations("classpath:/static/assets/");
    verify(registration).addResourceLocations("classpath:/product/");
  }

  @Test
  void verifyCreatedPageCssFilesExistOnClasspath() {
    assertThat(new ClassPathResource("product/classes/classes.css").exists()).isTrue();
    assertThat(new ClassPathResource("product/dashboard/dashboard.css").exists()).isTrue();
    assertThat(new ClassPathResource("product/teachers/teachers.css").exists()).isTrue();
    assertThat(new ClassPathResource("product/auth/auth.css").exists()).isTrue();
    assertThat(new ClassPathResource("product/timetable/timetable.css").exists()).isTrue();
  }
}
