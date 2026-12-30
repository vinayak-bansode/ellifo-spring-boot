package com.ellifo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import com.ellifo.backend.service.StudentImportExportService;
import com.ellifo.backend.service.CurrentUserService;
import com.ellifo.backend.repository.*;
import java.io.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

class StudentExportFormatTest {
  @Test void parentExportPreservesContactDataAndExcludesUnrelatedFields() throws Exception {
    byte[] source;
    try (var book = new XSSFWorkbook(); var bytes = new ByteArrayOutputStream()) {
      var sheet = book.createSheet("Students");
      var header = sheet.createRow(0); var row = sheet.createRow(1);
      String[] names = {"first_name", "parent_phone", "blood_group", "class_name"};
      String[] values = {"Asha", "0987654321", "O+", "Grade 1"};
      for(int i=0;i<names.length;i++){header.createCell(i).setCellValue(names[i]);row.createCell(i).setCellValue(values[i]);}
      book.write(bytes); source=bytes.toByteArray();
    }
    var service = spy(new StudentImportExportService(mock(StandardRepository.class),mock(StudentRepository.class),mock(StudentStandardRepository.class),mock(CurrentUserService.class),mock(com.ellifo.backend.service.OrganizationService.class)));
    doReturn(source).when(service).exportForCurrentOrganization(12);
    try(var result=new XSSFWorkbook(new ByteArrayInputStream(service.exportForCurrentOrganization(12,"parents")))) {
      var sheet=result.getSheetAt(0);
      assertThat(sheet.getRow(0).getLastCellNum()).isEqualTo((short)3);
      assertThat(sheet.getRow(0).getCell(1).getStringCellValue()).isEqualTo("parent_phone");
      assertThat(sheet.getRow(1).getCell(1).getStringCellValue()).isEqualTo("0987654321");
      assertThat(sheet.getRow(1).getCell(2).getStringCellValue()).isEqualTo("Grade 1");
    }
  }
}
