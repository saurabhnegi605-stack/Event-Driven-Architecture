package com.saurabh.notificationservice.service;

import com.saurabh.notificationservice.domain.Notification;
import com.saurabh.notificationservice.domain.NotificationType;
import com.saurabh.notificationservice.email.EmailSender;
import com.saurabh.notificationservice.event.InventoryResultEvent;
import com.saurabh.notificationservice.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final EmailSender emailSender;
    private final NotificationRepository repository;

    public NotificationService(EmailSender emailSender, NotificationRepository repository) {
        this.emailSender = emailSender;
        this.repository = repository;
    }

    public void handleInventoryResult(InventoryResultEvent event) {
        boolean confirmed = event.status() == InventoryResultEvent.Status.RESERVED;

        NotificationType type = confirmed ? NotificationType.ORDER_CONFIRMED : NotificationType.ORDER_REJECTED;
        String subject = confirmed
                ? "Your order #" + event.orderId() + " is confirmed"
                : "Your order #" + event.orderId() + " could not be completed";
        String body = confirmed
                ? "Hi,\n\nGood news! Your order #" + event.orderId() + " has been confirmed.\n\nThank you for shopping with us."
                : "Hi,\n\nSorry, we could not complete your order #" + event.orderId() + ".\nReason: "
                + event.reason() + "\n\nYou have not been charged.";

        emailSender.send(event.customerEmail(), subject, body);
        repository.save(new Notification(event.orderId(), event.eventId(), event.customerEmail(), subject, type));

        log.info("Sent {} email for orderId={} to={}", type, event.orderId(), event.customerEmail());
    }
}