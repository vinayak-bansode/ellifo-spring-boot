package com.ellifo.backend.util;

public final class FamilyUtils {
  private FamilyUtils() {
  }

  public static String documentLabel(String type) {
    if (type == null)
      return "Certificate";
    return switch (type) {
      case "REPORT_CARD" -> "Report Card";
      case "ID_CARD" -> "ID Card";
      case "LC" -> "Leaving Certificate";
      case "BF" -> "Bonafide Certificate";
      default -> "Certificate";
    };
  }

  public static boolean sameContact(String first, String second) {
    return first != null && second != null && first.trim().equalsIgnoreCase(second.trim());
  }

  public static boolean samePhone(String first, String second) {
    if (first == null || second == null)
      return false;
    String normalizedFirst = first.replaceAll("\\D", "");
    String normalizedSecond = second.replaceAll("\\D", "");
    return normalizedFirst.length() >= 10
        && normalizedSecond.length() >= 10
        && normalizedFirst.substring(normalizedFirst.length() - 10)
            .equals(normalizedSecond.substring(normalizedSecond.length() - 10));
  }
}
