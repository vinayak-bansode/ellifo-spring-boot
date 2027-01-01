package com.ellifo.backend.controller.uicontroller;

import com.ellifo.backend.security.PermissionEvaluator;
import com.ellifo.backend.security.ProductUiAccess;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

/** Include page access decisions in the current HTML so navigation needs no extra request. */
@ControllerAdvice(basePackages = "com.ellifo.backend.controller.uicontroller")
public class UiNavigationModelAdvice {
  private final ObjectProvider<RequestMappingHandlerMapping> mappings;
  private final PermissionEvaluator evaluator;

  public UiNavigationModelAdvice(
      @Qualifier("requestMappingHandlerMapping") ObjectProvider<RequestMappingHandlerMapping> mappings,
      PermissionEvaluator evaluator) {
    this.mappings = mappings;
    this.evaluator = evaluator;
  }

  public record NavigationRule(String pattern, String denial, String editDenial) {}

  @ModelAttribute("uiNavigation")
  public List<NavigationRule> navigation(Authentication authentication) {
    var access = new ProductUiAccess(evaluator, authentication);
    return mappings.getObject().getHandlerMethods().entrySet().stream()
        .filter(entry -> entry.getValue().getBeanType().getPackageName()
            .equals("com.ellifo.backend.controller.uicontroller"))
        .filter(entry -> entry.getKey().getMethodsCondition().getMethods().isEmpty()
            || entry.getKey().getMethodsCondition().getMethods().contains(RequestMethod.GET))
        .filter(entry -> entry.getKey().getProducesCondition().getProducibleMediaTypes().isEmpty()
            || entry.getKey().getProducesCondition().getProducibleMediaTypes().contains(MediaType.TEXT_HTML))
        .flatMap(entry -> entry.getKey().getPatternValues().stream())
        .distinct()
        .map(PathPatternParser.defaultInstance::parse)
        .sorted(PathPattern.SPECIFICITY_COMPARATOR)
        .map(path -> {
          String route = path.getPatternString();
          // JavaScript has no \Q...\E quoting; escape literal regex characters explicitly.
          String regex = Arrays.stream(route.split("/", -1))
              .map(segment -> segment.startsWith("{") && segment.endsWith("}") ? "[^/]+"
                  : segment.replaceAll("([\\\\.\\[\\]{}()*+?^$|])", "\\\\$1"))
              .collect(Collectors.joining("/"));
          return new NavigationRule("^" + regex + "$", access.pageDenial(route, false), access.pageDenial(route, true));
        }).toList();
  }
}
