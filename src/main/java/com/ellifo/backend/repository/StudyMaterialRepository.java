package com.ellifo.backend.repository;
import com.ellifo.backend.entity.StudyMaterial;import org.springframework.data.jpa.repository.JpaRepository;import java.util.*;
public interface StudyMaterialRepository extends JpaRepository<StudyMaterial,Integer>{List<StudyMaterial> findAllByOrganizationIdAndAcademicYearIdOrderByCreatedAtDesc(Integer organizationId,Integer academicYearId);Optional<StudyMaterial> findByIdAndOrganizationId(Integer id,Integer organizationId);}
