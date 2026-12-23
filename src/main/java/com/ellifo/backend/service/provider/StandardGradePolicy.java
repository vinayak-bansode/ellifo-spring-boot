package com.ellifo.backend.service.provider;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component("standardGradePolicy")
public class StandardGradePolicy implements TemplateGradePolicy {
  @Override
  public String gradePercentage(double percentage) {
    double p = percentage;
    return p >= 92 ? "O" : p >= 82 ? "A+" : p >= 72 ? "A" : p >= 62 ? "B+" : p >= 52 ? "B" : p >= 36 ? "C" : "Fail";
  }

  @Override
  public Map<String, Object> getGradeMetadata() {
    return Map.of("ranges", List.of("92-100", "82-91", "72-81", "62-71", "52-61", "36-51", "0-35"),
        "labels", List.of("O", "A+", "A", "B+", "B", "C", "Fail"));
  }
}
