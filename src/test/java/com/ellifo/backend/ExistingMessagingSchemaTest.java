package com.ellifo.backend;

import static org.assertj.core.api.Assertions.assertThat;

import com.ellifo.backend.entity.ContactEnquiry;
import com.ellifo.backend.entity.MessageTemplate;
import com.ellifo.backend.entity.PlatformAdminMessage;
import com.ellifo.backend.repository.PlatformAdminMessageRepository;
import org.hibernate.FlushMode;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;

/** Optional read-only check against an existing MySQL schema; never starts the application. */
@EnabledIfEnvironmentVariable(named = "ELLIFO_SCHEMA_DB_URL", matches = ".+")
class ExistingMessagingSchemaTest {
  @Test
  void mappingsValidateAndReadExistingTemplatesAndHistoryWithoutSchemaChanges() throws Exception {
    var registry = new StandardServiceRegistryBuilder()
        .applySetting("jakarta.persistence.jdbc.url", System.getenv("ELLIFO_SCHEMA_DB_URL"))
        .applySetting("jakarta.persistence.jdbc.user", System.getenv("ELLIFO_SCHEMA_DB_USER"))
        .applySetting("jakarta.persistence.jdbc.password", System.getenv("ELLIFO_SCHEMA_DB_PASSWORD"))
        .applySetting("jakarta.persistence.jdbc.driver", "com.mysql.cj.jdbc.Driver")
        .applySetting("hibernate.hbm2ddl.auto", "validate")
        .applySetting("hibernate.show_sql", "false")
        .applySetting("hibernate.jdbc.time_zone", "UTC")
        .build();
    try (var factory = new MetadataSources(registry)
        .addAnnotatedClass(PlatformAdminMessage.class).addAnnotatedClass(MessageTemplate.class)
        .addAnnotatedClass(ContactEnquiry.class).buildMetadata().buildSessionFactory();
        var session = factory.openSession()) {
      session.setDefaultReadOnly(true);
      session.setHibernateFlushMode(FlushMode.MANUAL);
      var transaction = session.beginTransaction();
      try {
        var templates = session.createSelectionQuery(
            "from MessageTemplate where organizationId = -1", MessageTemplate.class).getResultList();
        assertThat(templates).isNotEmpty();
        var historyQuery = PlatformAdminMessageRepository.class.getMethod("findHistory", String.class,
            com.ellifo.backend.constants.MessageChannel.class, com.ellifo.backend.constants.SentMessageStatus.class,
            Integer.class, Pageable.class).getAnnotation(Query.class).value();
        var history = session.createSelectionQuery(historyQuery, PlatformAdminMessage.class)
            .setParameter("search", "").setParameter("channel", null).setParameter("status", null)
            .setParameter("enquiryId", null).setMaxResults(200).getResultList();
        assertThat(history).isNotEmpty();
        assertThat(history).allSatisfy(message -> assertThat(message.getCreatedAt()).isNotNull());
      } finally {
        transaction.rollback();
      }
    } finally {
      StandardServiceRegistryBuilder.destroy(registry);
    }
  }
}
