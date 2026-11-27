package service;

import exceptions.InvalidSubscriptionException;
import model.Subscription;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Тесты генератора данных Datafaker (ЭТАП 3).
 */
class SubscriptionGeneratorTest {

    @Test
    @DisplayName("11. Datafaker генерирует 50 подписок с уникальными e-mail")
    void shouldGenerateFiftyUniqueSubscriptions() throws InvalidSubscriptionException {
        // Arrange
        SubscriptionGenerator generator = new SubscriptionGenerator();

        // Act
        List<Subscription> subscriptions = generator.generate(50);

        // Assert
        assertEquals(50, subscriptions.size());
        long uniqueEmails = subscriptions.stream()
                .map(Subscription::getEmail)
                .collect(Collectors.toSet())
                .size();
        assertEquals(50, uniqueEmails);
    }

    @Test
    @DisplayName("12. Сгенерированные данные валидны: e-mail с @ и положительный чек")
    void shouldGenerateValidRealisticData() throws InvalidSubscriptionException {
        // Arrange
        SubscriptionGenerator generator = new SubscriptionGenerator();

        // Act
        List<Subscription> subscriptions = generator.generate(50);

        // Assert
        assertTrue(subscriptions.stream().allMatch(s -> s.getEmail().contains("@")));
        assertTrue(subscriptions.stream().allMatch(s -> s.calculateBillingPrice() > 0));
        assertTrue(subscriptions.stream().allMatch(s -> s.getOwnerName() != null
                && !s.getOwnerName().isBlank()));
    }
}
