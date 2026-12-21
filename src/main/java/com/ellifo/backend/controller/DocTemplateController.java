package com.ellifo.backend.controller;

import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.UserRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class DocTemplateController {
    private final JdbcTemplate jdbcTemplate;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    @GetMapping("/templates")
    public ApiResponseDto<List<Map<String, Object>>> list(Authentication authentication) {
        User user = userRepository.findById(Integer.valueOf(authentication.getName())).orElseThrow();
        Integer organizationId = user.getOrganization() == null ? -1 : user.getOrganization().getId();
        List<Map<String, Object>> templates = jdbcTemplate.query(
                "SELECT id, title, description, image_url, type, is_favorite, is_premium, category, " +
                        "status, tags, created_by, display_name, schema_data, created_at, updated_at " +
                        "FROM doc_templates WHERE (organization_id IS NULL OR organization_id = ?) " +
                        "AND (status IS NULL OR status <> 'INACTIVE') ORDER BY created_at DESC",
                (resultSet, rowNumber) -> mapTemplate(resultSet), organizationId);

        return ApiResponseDto.success("Templates fetched successfully", templates);
    }

    private Map<String, Object> mapTemplate(ResultSet resultSet) throws SQLException {
        Map<String, Object> template = new LinkedHashMap<>();
        template.put("id", resultSet.getInt("id"));
        template.put("title", resultSet.getString("title"));
        template.put("description", resultSet.getString("description"));
        template.put("image_url", resultSet.getString("image_url"));
        template.put("type", resultSet.getString("type"));
        boolean favorite = resultSet.getBoolean("is_favorite");
        template.put("favorite", favorite);
        template.put("is_favorite", favorite);
        template.put("premium", resultSet.getBoolean("is_premium"));
        template.put("category", resultSet.getString("category"));
        template.put("status", resultSet.getString("status"));
        template.put("tags", jsonList(resultSet.getString("tags")));
        template.put("createdBy", resultSet.getString("created_by"));
        template.put("display_name", resultSet.getString("display_name"));
        template.put("schema_data", jsonMap(resultSet.getString("schema_data")));
        template.put("createdAt", resultSet.getTimestamp("created_at") == null
                ? null : resultSet.getTimestamp("created_at").toInstant().toString());
        template.put("updatedAt", resultSet.getTimestamp("updated_at") == null
                ? null : resultSet.getTimestamp("updated_at").toInstant().toString());
        return template;
    }

    private List<String> jsonList(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        try {
            return objectMapper.readValue(json, new TypeReference<>() { });
        } catch (Exception exception) {
            return List.of();
        }
    }

    private Map<String, Object> jsonMap(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() { });
        } catch (Exception exception) {
            return Map.of();
        }
    }
}
