package com.ticketbooking.bookingservice.client;

import com.ticketbooking.bookingservice.dto.NotificationRequest;
import com.ticketbooking.bookingservice.dto.NotificationResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "notification-service")
public interface NotificationClient {

    @PostMapping("/api/notifications")
    NotificationResponse create(@RequestBody NotificationRequest request);
}
