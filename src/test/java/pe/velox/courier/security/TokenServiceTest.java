package pe.velox.courier.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.lang.reflect.Field;
import org.junit.jupiter.api.Test;
import pe.velox.courier.domain.UserAccount;
import pe.velox.courier.web.JsonCodec;

class TokenServiceTest {
    @Test
    void signsAndValidatesRoleScope() throws Exception {
        TokenService service = new TokenService();
        service.json = new JsonCodec();
        service.initialize();

        UserAccount account = new UserAccount();
        setId(account, 42);
        account.setNombre("Usuario de prueba");
        account.setEmail("prueba@velox.pe");
        account.setRol("motorizado");
        account.setIdMotorizado(7);

        String token = service.create(account);
        AuthenticatedUser user = service.verify(token);
        assertNotNull(user);
        assertEquals(42, user.id());
        assertEquals(7, user.idMotorizado());
        assertEquals("motorizado", user.rol());
        assertNull(service.verify(token + "alterado"));
    }

    private void setId(UserAccount account, int value) throws Exception {
        Field field = UserAccount.class.getDeclaredField("id");
        field.setAccessible(true);
        field.set(account, value);
    }
}
