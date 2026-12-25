package com.saurabh.notificationservice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.saurabh.notificationservice.domain.Notification;
import com.saurabh.notificationservice.domain.NotificationType;
import com.saurabh.notificationservice.email.EmailSender;
import com.saurabh.notificationservice.event.InventoryResultEvent;
import com.saurabh.notificationservice.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock EmailSender emailSender;
    @Mock NotificationRepository repository;

    NotificationService service;

    @BeforeEach
    void setUp() {
        service = new NotificationService(emailSender, repository);
    }

    @Test
    void sendsConfirmationEmailAndRecordsIt() {
        service.handleInventoryResult(new InventoryResultEvent("e1", 42L, "a@b.com",
                InventoryResultEvent.Status.RESERVED, null));

        InOrder inOrder = inOrder(repository, emailSender);   // record first, then send
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        inOrder.verify(repository).save(captor.capture());
        inOrder.verify(emailSender).send(eq("a@b.com"), contains("confirmed"), contains("#42"));
        assertThat(captor.getValue().getType()).isEqualTo(NotificationType.ORDER_CONFIRMED);
        assertThat(captor.getValue().getEventId()).isEqualTo("e1");
    }

    @Test
    void sendsRejectionEmailWithReason() {
        service.handleInventoryResult(new InventoryResultEvent("e2", 42L, "a@b.com",
                InventoryResultEvent.Status.FAILED, "Insufficient stock"));

        verify(emailSender).send(eq("a@b.com"), contains("could not be completed"), contains("Insufficient stock"));
    }

    @Test
    void skipsDuplicateEvent() {
        when(repository.existsByEventId("e3")).thenReturn(true);

        service.handleInventoryResult(new InventoryResultEvent("e3", 42L, "a@b.com",
                InventoryResultEvent.Status.RESERVED, null));

        verifyNoInteractions(emailSender);
        verify(repository, never()).save(any());
    }

    @Test
    void propagatesEmailFailureSoRetryAndRollbackCanHappen() {
        doThrow(new MailSendException("SMTP down")).when(emailSender).send(any(), any(), any());

        assertThatThrownBy(() -> service.handleInventoryResult(new InventoryResultEvent("e4", 42L, "a@b.com",
                InventoryResultEvent.Status.RESERVED, null)))
                .isInstanceOf(MailSendException.class);
    }
}