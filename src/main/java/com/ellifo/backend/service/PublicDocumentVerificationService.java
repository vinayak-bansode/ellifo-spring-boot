package com.ellifo.backend.service;

import com.ellifo.backend.entity.DocumentVerification;
import com.ellifo.backend.repository.DocumentVerificationRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class PublicDocumentVerificationService {
  private final DocumentVerificationRepository verifications;
  private final OrganizationRepository organizations;

  @Transactional(readOnly = true)
  public Map<String, Object> verify(String token) {
    DocumentVerification record =
        verifications
            .findByToken(token)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Document verification record not found"));
    String organizationName =
        organizations
            .findById(record.getOrganizationId())
            .map(organization -> organization.getName())
            .orElse("School ERP");
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("schoolName", organizationName);
    result.put("documentType", record.getDocumentType());
    result.put("title", record.getTitle());
    result.put("issuedAt", record.getCreatedAt());
    result.put("details", record.getData() == null ? Map.of() : record.getData());
    return result;
  }
}
