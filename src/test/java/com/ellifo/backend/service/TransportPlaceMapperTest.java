package com.ellifo.backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TransportPlaceMapperTest {
  @Test
  void nominatimResultsUseFieldsParsedByFlutterTransportModel() {
    List<Map<String, Object>> results = TransportPlaceMapper.nominatim(List.of(Map.of(
        "name", "School Gate",
        "display_name", "School Gate, Main Road, Pune",
        "lat", "18.5204",
        "lon", "73.8567")));

    assertThat(results).containsExactly(Map.of(
        "name", "School Gate",
        "display_name", "School Gate, Main Road, Pune",
        "latitude", 18.5204,
        "longitude", 73.8567));
  }

  @Test
  void googleAutocompleteAndDetailsKeepPlaceIdSessionFlowResponseShape() {
    Map<String, Object> autocomplete = Map.of("suggestions", List.of(Map.of(
        "placePrediction", Map.of(
            "placeId", "fixture_place_1",
            "text", Map.of("text", "Fixture School Gate, Pune"),
            "structuredFormat", Map.of("mainText", Map.of("text", "Fixture School Gate"))))));
    assertThat(TransportPlaceMapper.googleAutocomplete(autocomplete, "school"))
        .singleElement().satisfies(result -> {
          assertThat(result).containsEntry("name", "Fixture School Gate")
              .containsEntry("display_name", "Fixture School Gate, Pune")
              .containsEntry("place_id", "fixture_place_1");
          assertThat(result.get("latitude")).isNull();
          assertThat(result.get("longitude")).isNull();
        });

    Map<String, Object> details = TransportPlaceMapper.googleDetails(Map.of(
        "formattedAddress", "Fixture School Gate, Pune",
        "location", Map.of("latitude", 18.5204, "longitude", 73.8567)), "fixture_place_1");
    assertThat(details).containsExactly(
        Map.entry("display_name", "Fixture School Gate, Pune"),
        Map.entry("latitude", 18.5204),
        Map.entry("longitude", 73.8567),
        Map.entry("place_id", "fixture_place_1"));
  }
}
