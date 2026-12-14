package com.ppl.erp.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
class AccountCreationMail {

    private final ObjectProvider<JavaMailSender> mailSenders;
    private final String from;

    AccountCreationMail(ObjectProvider<JavaMailSender> mailSenders,
                        @Value("${erp.mail.from:${spring.mail.username:}}") String from) {
        this.mailSenders = mailSenders;
        this.from = from;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void send(AccountAdmin.AccountCreated account) {
        JavaMailSender mailSender = mailSenders.getIfAvailable();
        if (mailSender == null || from.isBlank()) {
            log.warn("账号 {} 的创建通知未发送，系统邮件服务或发件地址未配置", account.id());
            return;
        }

        var mail = new SimpleMailMessage();
        mail.setFrom(from);
        mail.setTo(account.email());
        mail.setSubject("PPL ERP 账号创建成功");
        mail.setText("""
                %s，您好！

                您的 PPL ERP 账号已创建成功，用户名为 %s。
                首次登录时，请按系统提示修改密码。

                PPL ERP 系统
                """.formatted(account.displayName(), account.username()));
        try {
            mailSender.send(mail);
        } catch (MailException ex) {
            log.warn("账号 {} 的创建通知发送失败（{}）", account.id(), ex.getClass().getSimpleName());
        }
    }
}
