package com.ellifo.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ellifo.backend.dto.OrganizationConfigurationRequestDto;
import com.ellifo.backend.entity.Organization;
import com.ellifo.backend.entity.OrganizationConfiguration;
import com.ellifo.backend.repository.OrganizationConfigurationRepository;
import com.ellifo.backend.security.PermissionEvaluator;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class OrganizationConfigurationServiceTest {
  @Test
  void upsertPersistsTheExplicitActiveSettingAndRetainsItWhenOmitted() {
    var repository = mock(OrganizationConfigurationRepository.class);
    var user = mock(CurrentUserService.class);
    var organization = new Organization();
    organization.setId(3);
    var configuration = new OrganizationConfiguration();
    configuration.setId(4);
    configuration.setOrganization(organization);
    configuration.setConfigType("weekday_config");
    configuration.setActive(true);
    when(user.organizationId()).thenReturn(3);
    when(user.userId()).thenReturn(7);
    when(repository.findByOrganization_IdAndConfigType(3, "weekday_config"))
        .thenReturn(Optional.of(configuration));
    when(repository.save(any(OrganizationConfiguration.class))).thenAnswer(call -> call.getArgument(0));
    var mapper = new ObjectMapper();
    var service = new OrganizationConfigurationService(repository, user, mock(PermissionEvaluator.class), mapper, mock(EntityManager.class));
    var request = new OrganizationConfigurationRequestDto();
    request.setConfigData(mapper.valueToTree(Map.of("week_off_days", java.util.List.of("SUNDAY"))));
    request.setActive(false);
    service.upsert("weekday_config", request);
    assertThat(configuration.isActive()).isFalse();
    request.setActive(null);
    service.upsert("weekday_config", request);
    assertThat(configuration.isActive()).isFalse();
    request.setActive(true);
    service.upsert("weekday_config", request);
    assertThat(configuration.isActive()).isTrue();
  }
}
