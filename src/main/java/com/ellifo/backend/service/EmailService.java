package com.ellifo.backend.service;

public interface EmailService {
  void sendHtml(String to, String subject, String html);
}
