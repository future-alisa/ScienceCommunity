package com.alisa.service;

import com.alisa.mapper.CommunityMapper;
import com.alisa.mapper.CommunityUserMapper;
import com.alisa.model.Community;
import com.alisa.model.CommunityUser;
import com.alisa.model.UserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CommunityAccessServiceTest {
    private final CommunityMapper communities = mock(CommunityMapper.class);
    private final CommunityUserMapper members = mock(CommunityUserMapper.class);
    private final CommunityAccessService access = new CommunityAccessService();

    CommunityAccessServiceTest() {
        ReflectionTestUtils.setField(access, "communities", communities);
        ReflectionTestUtils.setField(access, "members", members);
        var community = new Community();
        community.setCommunityId("community");
        when(communities.selectByPrimaryKey("community")).thenReturn(community);
    }

    @AfterEach void clearUser() {
        UserContext.remove();
    }

    @Test void guestCanReadPublicCommunityButCannotReadPrivateCommunity() {
        UserContext.remove();
        var community = communities.selectByPrimaryKey("community");
        community.setVisibility("public");
        assertDoesNotThrow(() -> access.requireReadable("community"));
        assertDoesNotThrow(() -> access.requirePublicJoin("community"));

        community.setVisibility("private");
        assertEquals(404, assertThrows(ResponseStatusException.class,
            () -> access.requireReadable("community")).getStatusCode().value());
        assertEquals(403, assertThrows(ResponseStatusException.class,
            () -> access.requirePublicJoin("community")).getStatusCode().value());
        verifyNoInteractions(members);
    }

    @Test void privateCommunityRequiresCurrentMembership() {
        communities.selectByPrimaryKey("community").setVisibility("private");
        var context = new UserContext();
        context.setUserId("user");
        UserContext.set(context);

        assertFalse(access.canRead("community"));
        when(members.selectByExample(any())).thenReturn(List.of(new CommunityUser()));
        assertTrue(access.canRead("community"));
        verify(members, times(2)).selectByExample(argThat(filter -> filter.getOredCriteria().get(0).getAllCriteria()
            .stream().map(criterion -> criterion.getValue()).toList().equals(List.of("community", "user"))));
    }
}
