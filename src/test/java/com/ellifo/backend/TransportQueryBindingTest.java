package com.ellifo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ellifo.backend.controller.TransportController;
import com.ellifo.backend.dto.*;
import com.ellifo.backend.service.TransportManagementService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.util.List;

class TransportQueryBindingTest {
  @Test void transportFiltersBindTheSnakeCaseNamesUsedByBothClients() throws Exception {
    var service = mock(TransportManagementService.class);
    doReturn(ApiResponseDto.success(List.of())).when(service).assignments(any());
    doReturn(ApiResponseDto.success(List.of())).when(service).trips(any());
    var mvc = MockMvcBuilders.standaloneSetup(new TransportController(service)).build();
    mvc.perform(get("/transport/assignments").param("route_id","4").param("stop_id","7")).andExpect(status().isOk());
    var assignments = ArgumentCaptor.forClass(TransportAssignmentsQueryDto.class);
    verify(service).assignments(assignments.capture());
    assertThat(assignments.getValue().getRouteId()).isEqualTo(4);
    assertThat(assignments.getValue().getStopId()).isEqualTo(7);
    mvc.perform(get("/transport/trips").param("route_id","4").param("trip_type","PICKUP")).andExpect(status().isOk());
    var trips = ArgumentCaptor.forClass(TransportTripsQueryDto.class);
    verify(service).trips(trips.capture());
    assertThat(trips.getValue().getRouteId()).isEqualTo(4);
    assertThat(trips.getValue().getTripType()).isEqualTo("PICKUP");
  }
}
