package pe.velox.courier;

import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.ejb.Stateless;
import jakarta.persistence.Entity;
import org.junit.jupiter.api.Test;
import pe.velox.courier.domain.Order;
import pe.velox.courier.domain.UserAccount;
import pe.velox.courier.service.AuthService;
import pe.velox.courier.service.OrderService;

class ArchitectureTest {
    @Test
    void persistenceClassesAreJpaEntities() {
        assertTrue(Order.class.isAnnotationPresent(Entity.class));
        assertTrue(UserAccount.class.isAnnotationPresent(Entity.class));
    }

    @Test
    void businessServicesAreEjbs() {
        assertTrue(OrderService.class.isAnnotationPresent(Stateless.class));
        assertTrue(AuthService.class.isAnnotationPresent(Stateless.class));
    }
}
