package com.ellifo.backend.controller.uicontroller;

import com.ellifo.backend.service.LiveResourceService;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

/** Product resources must take precedence over the marketing-site fallback route. */
@Controller
@RequiredArgsConstructor
public class PublicProductResourceController {
  private final LiveResourceService resources;

  @GetMapping(value = "/auth.html", produces = MediaType.TEXT_HTML_VALUE)
  @ResponseBody
  public Resource googleCallback() throws IOException {
    return resources.resolve("static/auth.html");
  }

  @GetMapping(value = "/favicon.ico", produces = "image/x-icon")
  @ResponseBody
  public Resource favicon() throws IOException {
    return resources.resolve("static/favicon.ico");
  }
}
