package com.pharmapack.qms.demo;

import com.pharmapack.qms.auth.*;
import com.pharmapack.qms.batch.BatchService;
import org.junit.jupiter.api.*;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Who may start a demo; what it makes is tested through the API, against the real rules and database. */
class DemoBatchServiceTest {

    private final BatchService batches = mock(BatchService.class);
    private final DemoActors actors = mock(DemoActors.class);

    @AfterEach
    void tearDown() { TestLogin.clear(); }

    private DemoBatchService service(boolean enabled) {
        return new DemoBatchService(enabled, actors, null, null, batches, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null);
    }

    private void assertRefused(int code, boolean enabled) {
        var e = assertThrows(ResponseStatusException.class, () -> service(enabled).create(true));
        assertEquals(code, e.getStatusCode().value());
        verifyNoInteractions(batches, actors);
    }

    @Test
    void aSystemWithRealRecordsCanSwitchItOff() {
        TestLogin.as("ADMIN");
        assertRefused(409, false);
    }

    @Test
    void onlyAnAdministratorStartsADemo() {
        TestLogin.as("QA");
        assertRefused(403, true);
    }
}
