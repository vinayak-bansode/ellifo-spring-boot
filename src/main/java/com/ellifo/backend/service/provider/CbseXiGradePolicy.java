package com.ellifo.backend.service.provider;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component("cbseXiGradePolicy")
public class CbseXiGradePolicy implements TemplateGradePolicy {
  @Override
  public String gradePercentage(double percentage) {
    double p = percentage;
    return p >= 91 ? "A1"
        : p >= 81 ? "A2" : p >= 71 ? "B1" : p >= 61 ? "B2" : p >= 51 ? "C1" : p >= 41 ? "C2" : p >= 33 ? "D" : "E";
  }

  @Override
  public Map<String, Object> getGradeMetadata() {
    return Map.of("ranges", List.of("91-100", "81-90", "71-80", "61-70", "51-60", "41-50", "33-40", "32 & below"),
        "labels", List.of("A1", "A2", "B1", "B2", "C1", "C2", "D", "E"));
  }
}
