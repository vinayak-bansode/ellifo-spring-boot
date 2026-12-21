package com.ellifo.backend.repository;

import com.ellifo.backend.entity.ContactEnquiry;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContactEnquiryRepository extends JpaRepository<ContactEnquiry, Integer> {
}
