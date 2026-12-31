package com.backend.analytics.service;

import com.backend.analytics.document.UserEventDocument;
import com.backend.analytics.repository.UserEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class UserEventServiceTest {

    private UserEventRepository repo;
    private UserEventService service;

    @BeforeEach
    void setUp() {
        repo = mock(UserEventRepository.class);
        service = new UserEventService(repo);
    }

    @Test
    void recordPersistsMetadataOnly() {
        service.record(7L, "session_scored", "书友初识");

        ArgumentCaptor<UserEventDocument> cap = ArgumentCaptor.forClass(UserEventDocument.class);
        verify(repo).save(cap.capture());
        UserEventDocument doc = cap.getValue();
        assertAll(
                () -> assertEquals(7L, doc.getUserId()),
                () -> assertEquals("session_scored", doc.getEvent()),
                () -> assertEquals("书友初识", doc.getTarget()),
                () -> assertEquals("backend", doc.getPlatform()),
                () -> assertNotNull(doc.getCreatedAt()));
    }

    @Test
    void recordIgnoresMissingUserOrEvent() {
        service.record(null, "login", null);
        service.record(7L, " ", null);
        verifyNoInteractions(repo);
    }

    @Test
    void recordNeverBreaksBusinessWhenRepositoryFails() {
        when(repo.save(any())).thenThrow(new RuntimeException("mongo down"));
        assertDoesNotThrow(() -> service.record(7L, "login", null));
    }
}
