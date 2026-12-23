package com.ellifo.backend.service.provider;

import java.util.Map;

/** A report template owns its own grading rules and labels. */
public interface TemplateGradePolicy {
  String gradePercentage(double percentage);

  Map<String, Object> getGradeMetadata();
}
