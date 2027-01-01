package com.ellifo.backend.service;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.Otp;
import com.ellifo.backend.repository.OtpRepository;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.sql.DataSource;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class SuperAdminOperationsService {
  private final OtpRepository otps;
  private final DataSource dataSource;

  @Transactional(readOnly = true)
  public ApiResponseDto<?> otps(String search, String status) {
    String term = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
    String filter = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
    if (!List.of("", "VALID", "USED", "EXPIRED").contains(filter))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid OTP status");
    Instant now = Instant.now();
    var rows = otps.findAll(Sort.by(Sort.Direction.DESC, "createdAt")).stream()
        .filter(o -> term.isEmpty() || o.getEmail().toLowerCase(Locale.ROOT).contains(term))
        .filter(o -> filter.isEmpty() || filter.equals(o.isUsed() ? "USED"
            : o.getExpiresAt().isAfter(now) ? "VALID" : "EXPIRED"))
        .map(this::otpMap).toList();
    return ApiResponseDto.success(rows);
  }

  @Transactional
  public ApiResponseDto<?> deleteOtp(Integer id) {
    Otp otp = otps.findById(id).orElseThrow(() ->
        new ResponseStatusException(HttpStatus.NOT_FOUND, "OTP not found"));
    otps.delete(otp);
    return ApiResponseDto.success("OTP deleted", null);
  }

  public ApiResponseDto<?> databaseTables() {
    List<Map<String, Object>> tables = new ArrayList<>();
    try (Connection connection = dataSource.getConnection();
        ResultSet rows = connection.getMetaData().getTables(connection.getCatalog(),
            connection.getSchema(), "%", new String[] {"TABLE"})) {
      while (rows.next()) {
        // JDBC does not expose portable row estimates; avoid counting every production table.
        tables.add(Map.of("name", rows.getString("TABLE_NAME"), "approxRows", "?"));
      }
    } catch (SQLException ex) {
      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not list database tables", ex);
    }
    tables.sort(java.util.Comparator.comparing(t -> t.get("name").toString()));
    return ApiResponseDto.success(tables);
  }

  private Map<String, Object> otpMap(Otp otp) {
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("id", otp.getId()); row.put("email", otp.getEmail()); row.put("code", otp.getCode());
    row.put("otp_type", otp.getOtpType()); row.put("is_used", otp.isUsed());
    row.put("created_at", otp.getCreatedAt()); row.put("expires_at", otp.getExpiresAt());
    return row;
  }
}
