package com.ellifo.backend;

import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.ellifo.backend.controller.uicontroller.EventWebController;
import com.ellifo.backend.service.PublicDocumentVerificationService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class EventWebControllerTest {
  private final MockMvc mvc = MockMvcBuilders.standaloneSetup(
      new EventWebController(mock(PublicDocumentVerificationService.class))).build();

  @Test
  void eventListUsesItsOwnStyledTemplateAndScript() throws Exception {
    mvc.perform(get("/events")).andExpect(status().isOk())
        .andExpect(view().name("product/events/events"))
        .andExpect(model().attribute("activeNav", "events"))
        .andExpect(model().attribute("currentPath", "/events"));
  }

  @Test
  void oldListAndAnnouncementLinksUseTheSameCanonicalPage() throws Exception {
    for (String path : new String[] {"/academic-planner", "/academic-planner/list", "/events/list",
        "/announcements", "/announcements/list"})
      mvc.perform(get(path)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/events"));
  }

  @Test
  void legacyCreateEditAndDetailLinksReachWorkingScreens() throws Exception {
    mvc.perform(get("/academic-planner/form")).andExpect(redirectedUrl("/events/new"));
    mvc.perform(get("/academic-planner/form").param("id", "12"))
        .andExpect(redirectedUrl("/events/12/edit"));
    mvc.perform(get("/academic-planner/detail").param("id", "12"))
        .andExpect(redirectedUrl("/events/12"));
    mvc.perform(get("/events/new")).andExpect(view().name("product/events/event-form"));
    mvc.perform(get("/events/12/edit")).andExpect(view().name("product/events/event-form"))
        .andExpect(model().attribute("eventId", 12));
    mvc.perform(get("/events/12")).andExpect(view().name("product/events/event-detail"));
  }

  @Test
  void holidaysKeepTheirOwnPageAndFilter() throws Exception {
    mvc.perform(get("/holidays")).andExpect(view().name("product/holidays/holidays"))
        .andExpect(model().attribute("moduleApiPath", "/academic-planner/list?type=Holiday&status=Published&page=1&limit=500"));
  }
}
