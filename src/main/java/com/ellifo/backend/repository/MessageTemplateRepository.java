package com.ellifo.backend.repository;
import com.ellifo.backend.entity.MessageTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface MessageTemplateRepository extends JpaRepository<MessageTemplate,Integer> {
    List<MessageTemplate> findAllByOrganizationIdOrderByNameAsc(Integer organizationId);
    Optional<MessageTemplate> findByIdAndOrganizationId(Integer id,Integer organizationId);
}
