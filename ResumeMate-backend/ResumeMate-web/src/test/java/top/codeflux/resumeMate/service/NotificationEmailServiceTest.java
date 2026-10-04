package top.codeflux.resumeMate.service;

import jakarta.mail.BodyPart;
import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;
import top.codeflux.resumeMate.persistence.NotificationRepository;
import top.codeflux.resumeMate.persistence.NotificationRepository.ResumeGenerationEmailTarget;
import top.codeflux.resumeMate.service.storage.ResumeStorageRouter;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class NotificationEmailServiceTest {
    @SuppressWarnings("unchecked")
    private final ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
    private final NotificationRepository repository = mock(NotificationRepository.class);
    private final ResumeStorageRouter storage = mock(ResumeStorageRouter.class);
    private final JavaMailSender sender = mock(JavaMailSender.class);

    @Test
    void completedResumeIsAttachedAsPdfAndSentOnlyToItsOwner() throws Exception {
        byte[] pdf = "%PDF-test-content".getBytes(StandardCharsets.UTF_8);
        MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
        when(provider.getIfAvailable()).thenReturn(sender);
        when(repository.findResumeGenerationEmailTarget("owner", "resume"))
                .thenReturn(Optional.of(new ResumeGenerationEmailTarget(
                        "owner@example.test", "李明", "李明_Java简历.pdf", "private/key.pdf", "application/pdf")));
        when(storage.read("private/key.pdf")).thenReturn(pdf);
        when(sender.createMimeMessage()).thenReturn(message);

        service("smtp.example.test").sendResumeGenerationEmail("owner", "resume", "Java工程师");

        verify(sender).send(message);
        message.saveChanges();
        assertThat(message.getAllRecipients()).hasSize(1);
        assertThat(message.getAllRecipients()[0].toString()).isEqualTo("owner@example.test");
        assertThat(message.getSubject()).contains("简历生成完成");
        Multipart mixed = (Multipart) message.getContent();
        BodyPart attachment = mixed.getBodyPart(1);
        assertThat(attachment.isMimeType("application/pdf")).isTrue();
        assertThat(attachment.getFileName()).isEqualTo("李明_Java简历.pdf");
        assertThat(attachment.getInputStream().readAllBytes()).isEqualTo(pdf);
    }

    @Test
    void disabledMailDoesNotReadPrivateFilesOrQueryRecipients() {
        service("").sendResumeGenerationEmail("owner", "resume", "Java工程师");
        verifyNoInteractions(provider, repository, storage, sender);
    }

    @Test
    void senderInitializationFailureDoesNotBreakCompletedGeneration() {
        when(provider.getIfAvailable()).thenThrow(new IllegalStateException("mail initialization failed"));
        assertThatCode(() -> service("smtp.example.test").sendResumeGenerationEmail("owner", "resume", "Java"))
                .doesNotThrowAnyException();
        verifyNoInteractions(repository, storage);
    }

    @Test
    void missingRecipientNeverSendsAnAttachment() {
        when(provider.getIfAvailable()).thenReturn(sender);
        when(repository.findResumeGenerationEmailTarget("owner", "resume")).thenReturn(Optional.empty());
        service("smtp.example.test").sendResumeGenerationEmail("owner", "resume", "Java");
        verify(sender, never()).send(any(MimeMessage.class));
        verifyNoInteractions(storage);
    }

    private NotificationEmailService service(String host) {
        return new NotificationEmailService(provider, repository, storage, host, "sender@example.test", "http://localhost:5173");
    }
}
