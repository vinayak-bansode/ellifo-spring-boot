package com.ellifo.backend.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Shapes provider place results into the transport repository's stable JSON contract. */
final class TransportPlaceMapper {
  private TransportPlaceMapper() {}

  static List<Map<String, Object>> nominatim(List<Map<String, Object>> rows) {
    if (rows == null) return List.of();
    List<Map<String, Object>> results = new ArrayList<>();
    for (Map<String, Object> row : rows) {
      Double latitude = number(row.get("lat"));
      Double longitude = number(row.get("lon"));
      if (latitude == null || longitude == null) continue;
      String displayName = Objects.toString(row.get("display_name"), "");
      Map<String, Object> result = new LinkedHashMap<>();
      result.put("name", Objects.toString(row.get("name"), firstPart(displayName)));
      result.put("display_name", displayName);
      result.put("latitude", latitude);
      result.put("longitude", longitude);
      results.add(result);
    }
    return results;
  }

  static List<Map<String, Object>> googleAutocomplete(Map<?, ?> response, String query) {
    Object raw = response == null ? null : response.get("suggestions");
    if (!(raw instanceof List<?> suggestions)) return List.of();
    List<Map<String, Object>> results = new ArrayList<>();
    for (Object suggestion : suggestions) {
      if (!(suggestion instanceof Map<?, ?> suggestionMap)) continue;
      Object predictionValue = suggestionMap.get("placePrediction");
      if (!(predictionValue instanceof Map<?, ?> prediction)) continue;
      String placeId = Objects.toString(prediction.get("placeId"), "");
      if (placeId.isBlank()) continue;
      String displayName = nestedText(prediction.get("text"));
      Object structureValue = prediction.get("structuredFormat");
      String name = structureValue instanceof Map<?, ?> structure
          ? nestedText(structure.get("mainText")) : null;
      Map<String, Object> result = new LinkedHashMap<>();
      result.put("name", name == null || name.isBlank() ? query : name);
      result.put("display_name", displayName == null || displayName.isBlank() ? query : displayName);
      result.put("latitude", null);
      result.put("longitude", null);
      result.put("place_id", placeId);
      results.add(result);
      if (results.size() == 8) break;
    }
    return results;
  }

  static Map<String, Object> googleDetails(Map<?, ?> response, String placeId) {
    Object locationValue = response == null ? null : response.get("location");
    if (!(locationValue instanceof Map<?, ?> location))
      throw new IllegalArgumentException("Place has no location");
    Double latitude = number(location.get("latitude"));
    Double longitude = number(location.get("longitude"));
    if (latitude == null || longitude == null || Math.abs(latitude) > 90 || Math.abs(longitude) > 180
        || (latitude == 0 && longitude == 0))
      throw new IllegalArgumentException("Place has no location");
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("display_name", Objects.toString(response.get("formattedAddress"), ""));
    result.put("latitude", latitude);
    result.put("longitude", longitude);
    result.put("place_id", placeId);
    return result;
  }

  private static String nestedText(Object value) {
    if (!(value instanceof Map<?, ?> text)) return null;
    return Objects.toString(text.get("text"), null);
  }

  private static String firstPart(String displayName) {
    if (displayName == null || displayName.isBlank()) return "Place";
    return displayName.split(",", 2)[0].trim();
  }

  private static Double number(Object value) {
    if (value instanceof Number n) return n.doubleValue();
    try {
      return value == null ? null : Double.valueOf(value.toString());
    } catch (NumberFormatException ignored) {
      return null;
    }
  }
}
