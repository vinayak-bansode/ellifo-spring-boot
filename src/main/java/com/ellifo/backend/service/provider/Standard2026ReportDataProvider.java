package com.ellifo.backend.service.provider;

import com.ellifo.backend.service.TemplateDataProvider;
import com.ellifo.backend.entity.Exam;
import com.ellifo.backend.entity.ExamResult;
import java.math.BigDecimal;
import com.ellifo.backend.repository.ExamRepository;
import com.ellifo.backend.repository.ExamResultRepository;
import com.ellifo.backend.repository.SubjectRepository;
import com.ellifo.backend.repository.AttendanceRepository;
import com.ellifo.backend.repository.OrganizationRepository;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.service.StudentImportExportService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Standard report card layout, with its standard grading policy and subject
 * totals.
 */
@Component
public class Standard2026ReportDataProvider extends AbstractReportDataProvider implements TemplateDataProvider {
  private final StandardGradePolicy grading;
  private final ExamRepository exams;
  private final ExamResultRepository results;
  private final SubjectRepository subjects;

  public Standard2026ReportDataProvider(
      StudentImportExportService studentService,
      OrganizationRepository organizationRepository,
      UserRepository userRepository,
      AttendanceRepository attendanceRepository,
      StandardGradePolicy grading,
      ExamRepository exams,
      ExamResultRepository results,
      SubjectRepository subjects) {
    super(studentService, organizationRepository, userRepository, attendanceRepository);
    this.grading = grading;
    this.exams = exams;
    this.results = results;
    this.subjects = subjects;
  }

  @Override
  public boolean supportsTemplate(String key) {
    return key.contains("report-cards/2026-1");
  }

  @Override
  @org.springframework.transaction.annotation.Transactional(readOnly = true)
  public Map<String, Object> prepareTemplateData(String name, Map<String, Object> config,
      Integer studentId, Integer organizationId, Integer yearId) {
    Map<String,Object> out=prepareCommon(config,studentId,organizationId,yearId);
    List<Integer> ids=extractExamIds(config);
    List<Exam> examRows=ids.isEmpty()?List.of():exams.findAllByOrganizationIdAndAcademicYearIdAndIdIn(organizationId,yearId,ids);
    List<ExamResult> resultRows=ids.isEmpty()?List.of():results.findAllForStudent(ids,organizationId,yearId,studentId);
    Map<Integer,ExamResult> byExam=new HashMap<>();resultRows.forEach(r->byExam.put(r.getExamId(),r));
    Map<Integer, com.ellifo.backend.entity.Subject> subjectById=subjects.findAllByOrganization_IdAndIdIn(organizationId,examRows.stream().map(Exam::getSubjectId).filter(java.util.Objects::nonNull).distinct().toList()).stream().collect(java.util.stream.Collectors.toMap(com.ellifo.backend.entity.Subject::getId,s->s));
    Map<Integer,Map<String,Object>> bySubject=new LinkedHashMap<>();
    for(Exam exam:examRows){ExamResult result=byExam.get(exam.getId());if(result==null)continue;
      var subject=subjectById.get(exam.getSubjectId());
      Map<String,Object> row=bySubject.computeIfAbsent(exam.getSubjectId(),id->{Map<String,Object> m=new LinkedHashMap<>();m.put("serialNo",bySubject.size()+1);m.put("code",subject==null?"N/A":subject.getCode());m.put("name",subject==null?exam.getTitle():subject.getName());m.put("totalMarks",0d);m.put("obtainedMarks",0d);return m;});
      double max=parseNumber(result.getMaxMarks()),obtained=parseNumber(result.getMarks());
      row.put("totalMarks",parseNumber(row.get("totalMarks"))+max);row.put("obtainedMarks",parseNumber(row.get("obtainedMarks"))+obtained);
      row.put("grade",grading.gradePercentage(parseNumber(row.get("obtainedMarks"))/Math.max(1,parseNumber(row.get("totalMarks")))*100));
    }
    List<Map<String,Object>> list=new ArrayList<>(bySubject.values());
    double max=list.stream().mapToDouble(s->parseNumber(s.get("totalMarks"))).sum();
    double obtained=list.stream().mapToDouble(s->parseNumber(s.get("obtainedMarks"))).sum();
    double pct=max==0?0:roundToTwoDecimals(obtained/max*100);String grade=grading.gradePercentage(pct);
    out.put("subjects",list);
    out.put("marks",list.stream().map(s->Map.of("serialNo",s.get("serialNo"),"subject",s.get("name"),"total",s.get("totalMarks"),"obtained",s.get("obtainedMarks"),"grade",s.getOrDefault("grade","N/A"),"remark","")).toList());
    out.put("overall",buildOverallResultSummary(ids,organizationId,yearId,studentId,obtained,max,pct,grade));
    out.put("total",Map.of("maxMarks",max,"obtainedMarks",obtained,"totalMarks",max,"totalObtained",obtained));
    Object overall=out.get("overall");Object rank=overall instanceof Map<?,?> m?m.get("rank"):0;
    out.put("summary",Map.of("totalMarks",max,"totalObtained",obtained,"percentage",pct,"overallGrade",grade,"grade",grade,"rank",rank));
    Object report=out.get("report");Object year=report instanceof Map<?,?> m?m.get("academicYear"):"N/A";
    Object title=config.getOrDefault("termTitle",config.getOrDefault("termName",config.getOrDefault("term","Progress Report")));
    out.put("term",Map.of("title",title,"academicYear",year));out.put("grading",grading.getGradeMetadata());
    return out;
  }

  private List<Integer> extractExamIds(Map<String,Object> config){return extractIds(firstConfiguredValue(config,"examIds","exams"));}
  private Integer parseInteger(Object value){try{return value==null?null:Integer.valueOf(value.toString());}catch(NumberFormatException e){return null;}}
  private List<Integer> extractIds(Object raw){List<Integer> found=new ArrayList<>();if(raw instanceof Map<?,?> map){if(map.get("id")!=null)found.addAll(extractIds(map.get("id")));else map.values().forEach(v->found.addAll(extractIds(v)));}else if(raw instanceof Iterable<?> values)values.forEach(v->found.addAll(extractIds(v)));else{Integer id=parseInteger(raw);if(id!=null)found.add(id);}return found.stream().distinct().toList();}
  private Object firstConfiguredValue(Map<String,Object> map,String... keys){for(String key:keys)if(map.get(key)!=null)return map.get(key);return null;}
  private double parseNumber(Object value){try{return value instanceof BigDecimal d?d.doubleValue():Double.parseDouble(String.valueOf(value));}catch(Exception e){return 0;}}
  private double roundToTwoDecimals(double value){return Math.round(value*100.0)/100.0;}
  private Map<String,Object> buildOverallResultSummary(List<Integer> ids,Integer org,Integer year,Integer student,double obtained,double max,double percentage,String grade){Map<String,Object> out=new LinkedHashMap<>();out.put("totalObtained",obtained);out.put("totalMax",max);out.put("percentage",percentage);out.put("grade",grade);out.put("result",percentage>=33?"Passed":"Fail");if(ids.isEmpty()){out.put("rank",0);out.put("percentile",0);out.put("totalStudents",0);return out;}long count=results.countStudents(ids,org,year);BigDecimal total=results.totalForStudent(ids,org,year,student);long more=results.countScoringMore(ids,org,year,total),less=results.countScoringLess(ids,org,year,total);out.put("rank",more+1);out.put("percentile",count==0?0:roundToTwoDecimals((double)less/count*100));out.put("totalStudents",count);return out;}
}
