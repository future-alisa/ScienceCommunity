package com.alisa.service.serviceImpl;

import com.alisa.mapper.*;
import com.alisa.model.*;
import com.alisa.service.CommunityAccessService;
import com.alisa.service.ContentTags;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import java.util.Date;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DocumentServiceImplTest {
    DocumentMapper documents = mock(DocumentMapper.class);
    CategoryMapper categories = mock(CategoryMapper.class);
    ManagementMapper management = mock(ManagementMapper.class);
    ContentTagMapper tagMapper = mock(ContentTagMapper.class);
    CommunityAccessService access = mock(CommunityAccessService.class);
    DocumentServiceImpl service = new DocumentServiceImpl();
    @BeforeEach void setup() {
        ReflectionTestUtils.setField(service, "documents", documents);
        ReflectionTestUtils.setField(service, "tags", new ContentTags(tagMapper, management));
        ReflectionTestUtils.setField(service, "categories", categories);
        ReflectionTestUtils.setField(service, "management", management);
        ReflectionTestUtils.setField(service, "access", access);
        ReflectionTestUtils.setField(service, "json", new ObjectMapper());
        var category = new Category(); category.setCategoryName("base");
        when(categories.selectByPrimaryKey("category")).thenReturn(category);
        when(access.userId()).thenReturn("author");
    }
    Document document(String id) {
        var model = new Document();
        model.setDocumentId(id); model.setDocumentCommunityId("community");
        model.setDocumentCategoryId("category"); model.setDocumentAuthorId("author");
        model.setDocumentName(" Title "); model.setDocumentCreateDate(new Date(1000));
        model.setDocumentContent("[{\"type\":\"paragraph\",\"children\":[{\"text\":\"Content\"}]}]");
        return model;
    }
    @Test void editKeepsIdentityAuthorAndCreationTimeAndWritesContent() {
        var old = document("existing"); var edited = document("existing");
        edited.setDocumentAuthorId("forged"); edited.setDocumentCreateDate(new Date());
        when(documents.selectByPrimaryKey("existing")).thenReturn(old);
        service.upsert(edited);
        assertEquals("existing", edited.getDocumentId());
        assertEquals("author", edited.getDocumentAuthorId());
        assertEquals(old.getDocumentCreateDate(), edited.getDocumentCreateDate());
        assertEquals("Title", edited.getDocumentName());
        verify(documents).updateByPrimaryKeyWithBLOBs(edited);
        verify(documents, never()).insert(any());
    }
    @Test void createUsesAuthenticatedAuthorAndNewId() {
        var model = document(""); model.setDocumentAuthorId("forged");
        service.upsert(model);
        assertFalse(model.getDocumentId().isBlank()); assertEquals("author", model.getDocumentAuthorId());
        verify(documents).insert(model);
    }
    @Test void savesNormalizedTagsAndDistinguishesOmissionFromRemoval() {
        var existing = document("existing");
        when(documents.selectByPrimaryKey("existing")).thenReturn(existing);
        when(tagMapper.findTagId("PPO")).thenReturn("ppo-tag");
        when(tagMapper.documentTags(List.of("existing")))
            .thenReturn(List.of(new ContentTagMapper.Assignment("existing", "PPO")));
        var edited = document("existing");
        edited.setTags(List.of(" PPO ", "ppo"));
        service.upsert(edited);
        verify(management).deleteDocumentTags("existing");
        verify(tagMapper).linkDocument(anyString(), eq("existing"), eq("ppo-tag"));
        assertEquals(List.of("PPO"), edited.getTags());

        clearInvocations(management, tagMapper);
        var legacyEdit = document("existing");
        service.upsert(legacyEdit);
        verify(management, never()).deleteDocumentTags(anyString());
        assertEquals(List.of("PPO"), legacyEdit.getTags());

        when(tagMapper.documentTags(List.of("existing"))).thenReturn(List.of());
        var cleared = document("existing");
        cleared.setTags(List.of());
        service.upsert(cleared);
        verify(management).deleteDocumentTags("existing");
        verify(tagMapper, never()).linkDocument(anyString(), anyString(), anyString());
        assertEquals(List.of(), cleared.getTags());
    }

    @Test void changingOnlyTagsChecksEditPermissionAndLeavesDocumentRowUntouched() {
        var existing = document("existing");
        when(documents.selectByPrimaryKey("existing")).thenReturn(existing);
        when(tagMapper.findTagId("PPO")).thenReturn("ppo-tag");
        when(tagMapper.documentTags(List.of("existing")))
            .thenReturn(List.of(new ContentTagMapper.Assignment("existing", "PPO")));
        assertEquals(List.of("PPO"), service.updateTags("existing", List.of("PPO")));
        verify(tagMapper).linkDocument(anyString(), eq("existing"), eq("ppo-tag"));
        verify(documents, never()).updateByPrimaryKeyWithBLOBs(any());

        clearInvocations(tagMapper, management);
        existing.setDocumentAuthorId("someone-else");
        assertEquals(403, assertThrows(ResponseStatusException.class,
            () -> service.updateTags("existing", List.of())).getStatusCode().value());
        verifyNoInteractions(tagMapper, management);
    }

    @Test void ordinaryMemberCannotEditAnotherAuthorsDocument() {
        var old = document("existing"); old.setDocumentAuthorId("someone-else");
        when(documents.selectByPrimaryKey("existing")).thenReturn(old);
        assertEquals(403, assertThrows(ResponseStatusException.class, () -> service.upsert(document("existing"))).getStatusCode().value());
        verify(documents, never()).updateByPrimaryKeyWithBLOBs(any());
    }
    @Test void managerCanEditWithoutTakingAuthorship() {
        var old = document("existing"); old.setDocumentAuthorId("other");
        when(documents.selectByPrimaryKey("existing")).thenReturn(old);
        when(access.isManager("community")).thenReturn(true);
        var edited = document("existing"); service.upsert(edited);
        assertEquals("other", edited.getDocumentAuthorId());
    }
    @Test void documentCannotMoveAcrossCommunities() {
        var old = document("existing"); old.setDocumentCommunityId("other-community");
        when(documents.selectByPrimaryKey("existing")).thenReturn(old);
        assertThrows(ResponseStatusException.class, () -> service.upsert(document("existing")));
        verify(documents, never()).updateByPrimaryKeyWithBLOBs(any());
    }
    @Test void invalidContentAndMissingCategoryDoNotWrite() {
        var model = document(""); model.setDocumentContent("{}");
        assertThrows(ResponseStatusException.class, () -> service.upsert(model));
        model.setDocumentContent("[]"); assertThrows(ResponseStatusException.class, () -> service.upsert(model));
        final var invalid = document(""); invalid.setDocumentCategoryId("missing");
        assertThrows(ResponseStatusException.class, () -> service.upsert(invalid));
        verify(documents, never()).insert(any());
    }
    @Test void deleteChecksPermissionAndClearsTagRelations() {
        when(documents.selectByPrimaryKey("existing")).thenReturn(document("existing"));
        service.delete("existing");
        var order = inOrder(management, documents);
        order.verify(management).deleteDocumentTags("existing");
        order.verify(documents).deleteByPrimaryKey("existing");
    }
    @Test void emptyMembershipDoesNotReturnGlobalDocuments() {
        when(access.memberships()).thenReturn(List.of());
        assertTrue(service.getAll().isEmpty()); verify(documents, never()).selectByExample(any());
    }
    @Test void guestCanListAndReadDocumentsWithoutMembership() {
        var published = document("existing");
        when(documents.selectByPrimaryKey("existing")).thenReturn(published);
        when(documents.selectByExample(any())).thenReturn(List.of(published));
        assertSame(published, service.getById("existing"));
        assertEquals(List.of(published), service.getAllByComunityId("community", "category"));
        verify(access, times(2)).requireReadable("community");
        verifyNoMoreInteractions(access);
    }
    @Test void guestCannotEditOrDeletePublishedDocuments() {
        when(documents.selectByPrimaryKey("existing")).thenReturn(document("existing"));
        var unauthorized = new ResponseStatusException(org.springframework.http.HttpStatus.UNAUTHORIZED);
        doThrow(unauthorized).when(access).lock("community");
        doThrow(unauthorized).when(access).requireMember("community");
        assertEquals(401, assertThrows(ResponseStatusException.class, () -> service.upsert(document("existing"))).getStatusCode().value());
        assertEquals(401, assertThrows(ResponseStatusException.class, () -> service.delete("existing")).getStatusCode().value());
        verify(documents, never()).updateByPrimaryKeyWithBLOBs(any());
        verify(documents, never()).deleteByPrimaryKey(any());
    }
    @Test void embeddingRequiresPermissionToReadTheReferencedCommunity() {
        String targetId="0123456789abcdef0123456789abcdef";
        var target=document(targetId);target.setDocumentCommunityId("private-community");
        when(documents.selectByPrimaryKey(targetId)).thenReturn(target);
        doThrow(new ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN)).when(access).requireMember("private-community");
        var model=document("");model.setDocumentContent("[{\"type\":\"document-reference\",\"documentId\":\""+targetId+"\",\"name\":\"原文\",\"children\":[{\"text\":\"\"}]}]");
        assertEquals(403,assertThrows(ResponseStatusException.class,()->service.upsert(model)).getStatusCode().value());
        verify(documents,never()).insert(any());
    }
    @Test void documentCannotEmbedItself() {
        String id="0123456789abcdef0123456789abcdef";
        var model=document(id);model.setDocumentContent("[{\"type\":\"document-reference\",\"documentId\":\""+id+"\",\"name\":\"自身\",\"children\":[{\"text\":\"\"}]}]");
        assertEquals(400,assertThrows(ResponseStatusException.class,()->service.upsert(model)).getStatusCode().value());
        verify(documents,never()).updateByPrimaryKeyWithBLOBs(any());
    }
}
