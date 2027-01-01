package com.ellifo.backend.repository;

import com.ellifo.backend.constants.MessageChannel;
import com.ellifo.backend.constants.SentMessageStatus;
import com.ellifo.backend.entity.PlatformAdminMessage;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlatformAdminMessageRepository extends JpaRepository<PlatformAdminMessage, Integer> {
  @Query("""
      select m.enquiryId,
        sum(case when m.channel = com.ellifo.backend.constants.MessageChannel.EMAIL then 1 else 0 end),
        sum(case when m.channel = com.ellifo.backend.constants.MessageChannel.WHATSAPP then 1 else 0 end), max(m.createdAt)
      from PlatformAdminMessage m
      where m.enquiryId in :ids and m.status in (com.ellifo.backend.constants.SentMessageStatus.SENT,
        com.ellifo.backend.constants.SentMessageStatus.OPENED)
      group by m.enquiryId
      """)
  List<Object[]> followupSummary(@Param("ids") Collection<Integer> ids);

  @Query("""
      select m from PlatformAdminMessage m left join ContactEnquiry e on e.id = m.enquiryId
      where (:channel is null or m.channel = :channel)
        and (:status is null or m.status = :status)
        and (:enquiryId is null or m.enquiryId = :enquiryId)
        and (:search = '' or locate(:search, lower(m.recipient)) > 0
          or locate(:search, lower(m.subject)) > 0 or locate(:search, lower(m.body)) > 0
          or locate(:search, lower(m.sentBy)) > 0 or locate(:search, lower(e.name)) > 0
          or locate(:search, lower(m.templateName)) > 0)
      """)
  Page<PlatformAdminMessage> findHistory(@Param("search") String search,
      @Param("channel") MessageChannel channel, @Param("status") SentMessageStatus status,
      @Param("enquiryId") Integer enquiryId, Pageable pageable);
}
