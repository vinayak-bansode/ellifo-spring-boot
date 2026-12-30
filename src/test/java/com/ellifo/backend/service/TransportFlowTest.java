package com.ellifo.backend.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.ellifo.backend.dto.*;
import com.ellifo.backend.entity.*;
import com.ellifo.backend.repository.*;
import com.ellifo.backend.security.PermissionEvaluator;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TransportFlowTest {
  @Mock CurrentUserService current;
  @Mock UserRepository users;
  @Mock StudentRepository students;
  @Mock VehicleRepository vehicles;
  @Mock TransportRouteRepository routes;
  @Mock RouteStopRepository routeStops;
  @Mock StudentTransportRepository assignments;
  @Mock TransportTripRepository trips;
  @Mock TripStopRepository tripStops;
  @Mock TripStudentRepository tripStudents;
  @Mock TripLocationRepository locations;
  @Mock PermissionEvaluator permissionEvaluator;
  @InjectMocks TransportManagementService service;

  @Test void routeEditRetainsStopIdentityAndRadiusAndSavesPath() {
    when(current.organizationId()).thenReturn(1);
    TransportRoute route = new TransportRoute(); route.setId(2); route.setOrganizationId(1);
    route.setVehicleId(10); route.setDriverId(11);
    when(routes.findByIdAndOrganizationId(2, 1)).thenReturn(Optional.of(route));
    RouteStop stop = new RouteStop(); stop.setId(5); stop.setOrganizationId(1); stop.setRouteId(2);
    when(routeStops.findAllByOrganizationIdAndRouteIdOrderBySequence(1,2)).thenReturn(List.of(stop));
    TransportRouteStopRequestDto point = new TransportRouteStopRequestDto(); point.setId(5);
    point.setName("Market"); point.setLatitude(BigDecimal.valueOf(18.5)); point.setLongitude(BigDecimal.valueOf(73.8)); point.setRadiusMeters(125);
    TransportRouteRequestDto request = new TransportRouteRequestDto(); request.setName("North route"); request.setStops(List.of(point));
    request.setPathGeometry(List.of(List.of(18.5,73.8),List.of(18.6,73.9))); request.setDistanceMeters(1200); request.setDurationSeconds(300);

    service.saveRoute(2, request);

    assertThat(stop.getId()).isEqualTo(5);
    assertThat(stop.getRadiusMeters()).isEqualTo(125);
    assertThat(route.getPathGeometry()).isEqualTo(request.getPathGeometry());
    assertThat(route.getDistanceMeters()).isEqualTo(1200);
    assertThat(route.getVehicleId()).isNull();
    assertThat(route.getDriverId()).isNull();
    verify(routeStops, never()).deleteAll(any());
    verify(assignments, never()).findAllByOrganizationIdAndStopIdIn(any(), any());
  }

  @Test void vehicleDriverCanBeClearedByFullUpdate() {
    when(current.organizationId()).thenReturn(1);
    Vehicle vehicle = new Vehicle(); vehicle.setId(2); vehicle.setVehicleNumber("MH12-1234"); vehicle.setDriverId(3);
    when(vehicles.findByIdAndOrganizationId(2,1)).thenReturn(Optional.of(vehicle));
    service.saveVehicle(2, new TransportVehicleRequestDto());
    assertThat(vehicle.getDriverId()).isNull();
  }

  @Test void driverChoicesExcludeOtherStaffRoles() {
    when(current.organizationId()).thenReturn(1);
    User driver = user(1,"DRIVER"), teacher=user(2,"TEACHER");
    when(users.findAllByOrganization_IdAndRoleNotInOrderByRoleAscIdAsc(1,List.of("STUDENT","PARENT","ADMIN"))).thenReturn(List.of(driver, teacher));
    assertThat((List<?>)service.drivers().data()).hasSize(1);
  }

  @Test void vehicleRejectsAnUnrelatedStaffRoleAsDriver() {
    when(current.organizationId()).thenReturn(1);
    when(users.findByIdAndOrganization_Id(3,1)).thenReturn(Optional.of(user(3,"TEACHER")));
    TransportVehicleRequestDto request = new TransportVehicleRequestDto(); request.setVehicleNumber("MH12-1234"); request.setDriverId(3);
    assertThatThrownBy(() -> service.saveVehicle(null,request)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Driver role");
    verify(vehicles,never()).save(any());
  }

  @Test void dropTripReversesStopsAndIncludesOnlyItsAssignedRiders() {
    when(current.organizationId()).thenReturn(1); when(current.userId()).thenReturn(9);
    TransportRoute route=new TransportRoute(); route.setId(2);route.setOrganizationId(1);route.setDriverId(9);route.setName("North");
    when(routes.findByIdAndOrganizationId(2,1)).thenReturn(Optional.of(route));
    when(routes.findAllByOrganizationIdAndIdIn(eq(1),any())).thenReturn(List.of(route));
    RouteStop market=new RouteStop();market.setId(5);market.setSequence(1);
    RouteStop school=new RouteStop();school.setId(6);school.setSequence(2);
    when(routeStops.findAllByOrganizationIdAndRouteIdOrderBySequence(1,2)).thenReturn(List.of(market,school));
    when(trips.save(any())).thenAnswer(invocation->{TransportTrip trip=invocation.getArgument(0);trip.setId(77);return trip;});
    StudentTransport pickup=rider(10,"PICKUP"),drop=rider(11,"DROP"),both=rider(12,"BOTH");
    when(assignments.findAllByOrganizationId(1)).thenReturn(List.of(pickup,drop,both));
    TransportTripStartRequestDto request=new TransportTripStartRequestDto();request.setRouteId(2);request.setTripType("DROP");

    service.startTrip(request);

    @SuppressWarnings("unchecked") ArgumentCaptor<List<TripStop>> stopCaptor=ArgumentCaptor.forClass(List.class);
    verify(tripStops).saveAll(stopCaptor.capture());
    assertThat(stopCaptor.getValue()).extracting(TripStop::getStopId).containsExactly(6,5);
    assertThat(stopCaptor.getValue()).extracting(TripStop::getSequence).containsExactly(1,2);
    @SuppressWarnings("unchecked") ArgumentCaptor<List<TripStudent>> studentCaptor=ArgumentCaptor.forClass(List.class);
    verify(tripStudents).saveAll(studentCaptor.capture());
    assertThat(studentCaptor.getValue()).extracting(TripStudent::getStudentId).containsExactly(11,12);
  }

  private StudentTransport rider(int studentId,String type) {
    StudentTransport row=new StudentTransport();row.setStudentId(studentId);row.setRouteId(2);row.setStopId(5);row.setActive(true);row.setTripType(type);return row;
  }

  private User user(int id, String role) {
    User user=new User(); user.setId(id); user.setRole(role); user.setActive(true);
    user.setFirstName("Anil"); user.setLastName("Patil"); user.setEmail("driver@example.com");
    return user;
  }
}
