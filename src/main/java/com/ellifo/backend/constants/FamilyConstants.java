package com.ellifo.backend.constants;

import java.util.Set;

public final class FamilyConstants {
  private FamilyConstants() {}

  public static final Set<String> VIEWABLE_DOCUMENT_TYPES =
      Set.of("REPORT_CARD", "ID_CARD", "LC", "BF", "CERTIFICATE");
  public static final String ROLE_STUDENT = "STUDENT";
  public static final String ROLE_PARENT = "PARENT";
}
