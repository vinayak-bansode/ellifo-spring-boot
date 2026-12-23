package com.ellifo.backend.repository;

import com.ellifo.backend.entity.SyllabusMappingPosition;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SyllabusMappingPositionRepository
    extends JpaRepository<SyllabusMappingPosition, Integer> {
  List<SyllabusMappingPosition> findAllByMappingId(Integer mappingId);

  List<SyllabusMappingPosition> findAllByMappingIdIn(List<Integer> mappingIds);
}
