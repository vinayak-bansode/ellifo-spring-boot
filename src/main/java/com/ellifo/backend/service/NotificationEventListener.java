package com.ellifo.backend.service;

import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class NotificationEventListener {
  private final NotificationDispatchService dispatch;

  @Async
  @EventListener
  public void dispatch(NotificationEvent event) {
    dispatch.dispatch(event);
  }
}
