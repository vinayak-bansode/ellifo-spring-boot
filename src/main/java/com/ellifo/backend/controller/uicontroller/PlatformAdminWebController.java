package com.ellifo.backend.controller.uicontroller;

import com.ellifo.backend.security.RequiresPlatformAdmin;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@RequiresPlatformAdmin
public class PlatformAdminWebController {
  @GetMapping({"/super-admin/panel", "/super-admin/panel/"})
  public String panel() {
    return "super-admin/index";
  }
}
