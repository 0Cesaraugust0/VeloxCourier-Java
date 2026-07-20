package pe.velox.courier.service;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Stateless
public class SystemService {
    @PersistenceContext(unitName = "VeloxPU") EntityManager entityManager;
    public boolean databaseReady() {
        try { return ((Number) entityManager.createNativeQuery("SELECT 1").getSingleResult()).intValue() == 1; }
        catch (Exception error) { return false; }
    }
}
