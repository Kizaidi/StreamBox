package service;

import lombok.extern.slf4j.Slf4j;
import model.Subscription;

/**
 * Оповещение по e-mail.
 * <p>
 * ЭТАП 2 (Lombok): аннотация {@code @Slf4j} на этапе компиляции подставляет в класс
 * <pre>private static final org.slf4j.Logger log =
 *         org.slf4j.LoggerFactory.getLogger(EmailNotification.class);</pre>
 * Поэтому вместо {@code System.out.println} используется {@code log.info(...)}:
 * вывод можно отключить настройками без правки кода, в сообщении автоматически
 * появляются время/уровень/класс, а подстановка {@code {}} не склеивает строки,
 * если уровень логирования выключен.
 */
@Slf4j
public class EmailNotification implements Notification {

    @Override
    public void notifyClient(Subscription subscription, String message) {
        log.info("E-mail -> {} ({}): {}", subscription.getEmail(), subscription.getPlanName(), message);
    }
}
