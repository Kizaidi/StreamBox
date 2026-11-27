package service;

import lombok.extern.slf4j.Slf4j;
import model.Rental;

/**
 * Оповещение клиента проката по e-mail.
 * <p>
 * ЭТАП 2 (Lombok): аннотация {@code @Slf4j} на этапе компиляции подставляет в класс
 * <pre>private static final org.slf4j.Logger log =
 *         org.slf4j.LoggerFactory.getLogger(EmailNotification.class);</pre>
 * Поэтому вместо {@code System.out.println} используется {@code log.info(...)}:
 * вывод можно отключить настройками без правки кода, в сообщении автоматически
 * появляются время, уровень важности и имя класса, а подстановка {@code {}}
 * не выполняет склейку строк, если уровень логирования выключен.
 */
@Slf4j
public class EmailNotification implements Notification {

    @Override
    public void notifyClient(Rental rental, String message) {
        log.info("E-mail -> {} ({} x{} ч): {}", rental.getEmail(), rental.getBoatType(),
                rental.getHours(), message);
    }
}
