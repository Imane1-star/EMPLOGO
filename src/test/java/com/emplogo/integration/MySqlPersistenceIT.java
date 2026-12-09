package com.emplogo.integration;

import com.emplogo.dao.DatabaseConnection;
import com.emplogo.dao.IncidentDAO;
import com.emplogo.dao.InscriptionDAO;
import com.emplogo.model.Incident;
import com.emplogo.model.Inscription;
import com.emplogo.model.enums.StatutPresence;
import com.emplogo.model.enums.TypeIncident;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.Assumptions;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfSystemProperty(named = "emplogo.integration", matches = "true")
class MySqlPersistenceIT {
    private static final String URL_ENV = "EMPLOGO_IT_DB_URL";
    private static final String USER_ENV = "EMPLOGO_IT_DB_USER";
    private static final String PASSWORD_ENV = "EMPLOGO_IT_DB_PASSWORD";

    @BeforeAll
    static void configureDatabase() {
        String url = System.getenv(URL_ENV);
        String user = System.getenv(USER_ENV);
        String password = System.getenv(PASSWORD_ENV);
        assertNotNull(url, "Définissez la variable " + URL_ENV + " pour lancer les tests d'intégration.");
        assertNotNull(user, "Définissez la variable " + USER_ENV + " pour lancer les tests d'intégration.");
        assertNotNull(password, "Définissez la variable " + PASSWORD_ENV + " (une valeur vide est autorisée).");
        System.setProperty("employgo.db.url", url);
        System.setProperty("employgo.db.user", user);
        System.setProperty("employgo.db.password", password);
    }

    @AfterAll
    static void clearDatabaseConfiguration() {
        System.clearProperty("employgo.db.url");
        System.clearProperty("employgo.db.user");
        System.clearProperty("employgo.db.password");
    }

    @Test
    void databaseContainsRequiredPersistenceTables() throws Exception {
        try (Connection connection = DatabaseConnection.getConnection()) {
            for (String table : new String[]{"inscription", "presence", "affectation", "incident"}) {
                try (ResultSet rs = connection.getMetaData().getTables(
                        connection.getCatalog(), null, table, new String[]{"TABLE"})) {
                    assertTrue(rs.next(), "Table manquante : " + table);
                }
            }
        }
    }

    @Test
    void presenceWrittenByDaoCanBeReadBackAndOriginalValueIsRestored() throws Exception {
        int inscriptionId = findFirstConfirmedInscriptionId();
        Assumptions.assumeTrue(inscriptionId > 0,
                "Test ignoré : ajoutez au moins une inscription CONFIRMEE dans la base de test.");

        InscriptionDAO dao = new InscriptionDAO();
        String originalStatus = findPresenceStatus(inscriptionId);
        StatutPresence writtenStatus = "PRESENT".equals(originalStatus)
                ? StatutPresence.ABSENT : StatutPresence.PRESENT;
        try {
            dao.enregistrerPresence(inscriptionId, writtenStatus);
            Inscription reloaded = dao.findById(inscriptionId);
            assertNotNull(reloaded, "L'inscription doit être relue depuis MySQL.");
            assertEquals(writtenStatus, reloaded.getStatutPresence(),
                    "Le statut de présence doit survivre à une nouvelle lecture JDBC.");
        } finally {
            if (originalStatus == null) {
                dao.enregistrerPresence(inscriptionId, StatutPresence.NON_RENSEIGNE);
            } else {
                dao.enregistrerPresence(inscriptionId, StatutPresence.valueOf(originalStatus));
            }
        }
    }

    @Test
    void incidentInsertedByDaoCanBeReadBackAndDeleted() throws Exception {
        int affectationId = findFirstAffectationId();
        Assumptions.assumeTrue(affectationId > 0,
                "Test ignoré : ajoutez au moins une affectation dans la base de test.");

        Incident incident = new Incident();
        incident.setIdAffectation(affectationId);
        incident.setType(TypeIncident.AUTRE);
        incident.setGravite("MINEURE");
        incident.setDescription("Test d'intégration EMPLOGO - suppression automatique");
        incident.setDateHeure(LocalDateTime.now().minusMinutes(1));
        incident.setStatut("OUVERT");
        incident.setModeDeclaration("APPLICATION");

        IncidentDAO dao = new IncidentDAO();
        dao.insert(incident);
        assertTrue(incident.getIdIncident() > 0, "MySQL doit générer l'identifiant de l'incident.");
        try {
            Incident reloaded = dao.findById(incident.getIdIncident());
            assertNotNull(reloaded, "L'incident inséré doit être retrouvable après insertion.");
            assertEquals(incident.getDescription(), reloaded.getDescription());
            assertEquals(incident.getType(), reloaded.getType());
            assertEquals(affectationId, reloaded.getIdAffectation());
        } finally {
            dao.delete(incident.getIdIncident());
        }
        assertNull(dao.findById(incident.getIdIncident()),
                "L'incident de test doit être supprimé à la fin du test.");
    }

    private static int findFirstConfirmedInscriptionId() throws Exception {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT id_inscription FROM inscription WHERE statut='CONFIRMEE' ORDER BY id_inscription LIMIT 1");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static int findFirstAffectationId() throws Exception {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT id_affectation FROM affectation ORDER BY id_affectation LIMIT 1");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static String findPresenceStatus(int inscriptionId) throws Exception {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT statut FROM presence WHERE id_inscription = ?")) {
            ps.setInt(1, inscriptionId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }
}
