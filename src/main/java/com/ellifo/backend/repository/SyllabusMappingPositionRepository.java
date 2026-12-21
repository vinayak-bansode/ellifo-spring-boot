package com.ellifo.backend.repository;

import com.ellifo.backend.entity.SyllabusMappingPosition;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SyllabusMappingPositionRepository extends JpaRepository<SyllabusMappingPosition, Integer> {
    List<SyllabusMappingPosition> findAllByMappingId(Integer mappingId);
}
