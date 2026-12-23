package com.ellifo.backend.constants;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class PublicFormFieldDefaults {
  private PublicFormFieldDefaults() {
  }

  private record Field(String name, String label, String type, boolean required, boolean enabled) {
    Map<String, Object> asMap(int order) {
      Map<String, Object> value = new LinkedHashMap<>();
      value.put("name", name);
      value.put("label", label);
      value.put("type", type);
      value.put("required", required);
      value.put("enabled", enabled);
      value.put("order", order);
      return value;
    }
  }

  private static final List<Field> ENQUIRY = List.of(
      new Field("first_name", "First Name", "text", true, true),
      new Field("last_name", "Last Name", "text", true, true),
      new Field("phone", "Phone Number", "tel", true, true),
      new Field("email", "Email Address", "email", false, true),
      new Field("student_name", "Student Name", "text", false, false),
      new Field("enquiry_for_class", "Class Interested In", "text", false, false),
      new Field("date_of_birth", "Date of Birth", "date", false, false),
      new Field("gender", "Gender", "select", false, false),
      new Field("address", "Address", "textarea", false, false),
      new Field("city", "City", "text", false, false),
      new Field("state", "State", "text", false, false),
      new Field("parent_name", "Parent / Guardian Name", "text", false, false),
      new Field("parent_phone", "Parent Phone", "tel", false, false),
      new Field("source", "How did you hear about us?", "select", false, false),
      new Field("notes", "Message / Notes", "textarea", false, false));

  private static final List<Field> ADMISSION = List.of(
      new Field("first_name", "First Name", "text", true, true),
      new Field("last_name", "Last Name", "text", true, true),
      new Field("phone", "Phone", "tel", true, true),
      new Field("email", "Email", "email", false, true),
      new Field("date_of_birth", "Date of Birth", "date", true, true),
      new Field("gender", "Gender", "select", true, true),
      new Field("class_applied", "Class Applied For", "text", true, true),
      new Field("parent_name", "Parent / Guardian Name", "text", true, true),
      new Field("parent_phone", "Parent Phone", "tel", true, true),
      new Field("address", "Address", "textarea", false, true),
      new Field("middle_name", "Middle Name", "text", false, false),
      new Field("city", "City", "text", false, false),
      new Field("state", "State", "text", false, false),
      new Field("postal_code", "Postal Code", "text", false, false),
      new Field("blood_group", "Blood Group", "select", false, false),
      new Field("aadhar_number", "Aadhar Number", "text", false, false),
      new Field("religion", "Religion", "text", false, false),
      new Field("category", "Category", "text", false, false),
      new Field("caste", "Caste", "text", false, false),
      new Field("nationality", "Nationality", "text", false, false),
      new Field("mother_tongue", "Mother Tongue", "text", false, false),
      new Field("father_name", "Father Name", "text", false, false),
      new Field("father_phone", "Father Phone", "tel", false, false),
      new Field("father_occupation", "Father Occupation", "text", false, false),
      new Field("father_email", "Father Email", "email", false, false),
      new Field("mother_name", "Mother Name", "text", false, false),
      new Field("mother_phone", "Mother Phone", "tel", false, false),
      new Field("mother_occupation", "Mother Occupation", "text", false, false),
      new Field("mother_email", "Mother Email", "email", false, false),
      new Field("parent_email", "Parent Email", "email", false, false),
      new Field("previous_school_name", "Previous School Name", "text", false, false),
      new Field("previous_school_udise", "Previous School UDISE", "text", false, false),
      new Field("admission_type", "Admission Type", "select", false, false),
      new Field("rte_admission", "RTE Admission", "boolean", false, false),
      new Field("physically_handicapped", "Physically Handicapped", "boolean", false, false),
      new Field("disability_description", "Disability Details", "textarea", false, false),
      new Field("annual_family_income", "Annual Family Income", "number", false, false),
      new Field("transport_mode", "Transport Mode", "select", false, false),
      new Field("social_category", "Social Category", "select", false, false),
      new Field("minority_status", "Minority Status", "boolean", false, false),
      new Field("ews_status", "EWS Status", "boolean", false, false),
      new Field("bpl_status", "BPL Status", "boolean", false, false),
      new Field("remarks", "Additional Remarks", "textarea", false, false));

  public static List<Map<String, Object>> enquiryFields() {
    return asMaps(ENQUIRY);
  }

  public static List<Map<String, Object>> admissionFields() {
    return asMaps(ADMISSION);
  }

  public static List<Map<String, Object>> enabledFields(List<Map<String, Object>> fields) {
    return fields.stream().filter(field -> Boolean.TRUE.equals(field.get("enabled"))).toList();
  }

  private static List<Map<String, Object>> asMaps(List<Field> fields) {
    List<Map<String, Object>> result = new ArrayList<>(fields.size());
    for (int index = 0; index < fields.size(); index++)
      result.add(fields.get(index).asMap(index + 1));
    return List.copyOf(result);
  }
}
