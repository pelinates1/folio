package com.folio.service;

import com.folio.model.Note;
import com.folio.model.NoteVisibility;
import com.folio.model.StudyGroup;
import com.folio.model.User;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("unit")
class NoteAccessPolicyTest {

    private final NoteAccessPolicy policy = new NoteAccessPolicy();

    private User user(Long id, boolean privateAccount) {
        User u = new User("user" + id, "user" + id, "hash");
        ReflectionTestUtils.setField(u, "id", id);
        u.setPrivateAccount(privateAccount);
        return u;
    }

    @Test
    void privateNoteIsVisibleOnlyToOwner() {
        User owner = user(1L, false);
        User other = user(2L, false);
        Note note = new Note();
        note.setOwner(owner);
        note.setVisibility(NoteVisibility.PRIVATE);

        assertTrue(policy.canView(note, owner, false, false));
        assertFalse(policy.canView(note, other, true, true));
    }

    @Test
    void groupNoteIsVisibleOnlyToOwnerAndGroupMembers() {
        User owner = user(1L, false);
        User member = user(2L, false);
        User outsider = user(3L, false);
        Note note = new Note();
        note.setOwner(owner);
        note.setVisibility(NoteVisibility.GROUP);
        note.setGroup(new StudyGroup("Ekip", "", owner));

        assertTrue(policy.canView(note, owner, false, false));
        assertTrue(policy.canView(note, member, true, false));
        assertFalse(policy.canView(note, outsider, false, true));
    }

    @Test
    void publicNoteRespectsPrivateAccountFollowers() {
        User publicOwner = user(1L, false);
        User privateOwner = user(2L, true);
        User viewer = user(3L, false);

        Note openNote = new Note();
        openNote.setOwner(publicOwner);
        openNote.setVisibility(NoteVisibility.PUBLIC);

        Note privateAccountNote = new Note();
        privateAccountNote.setOwner(privateOwner);
        privateAccountNote.setVisibility(NoteVisibility.PUBLIC);

        assertTrue(policy.canView(openNote, viewer, false, false));
        assertFalse(policy.canView(privateAccountNote, viewer, false, false));
        assertTrue(policy.canView(privateAccountNote, viewer, false, true));
    }

    @Test
    void onlyOwnerCanModifyNote() {
        User owner = user(1L, false);
        User other = user(2L, false);
        Note note = new Note();
        note.setOwner(owner);

        assertTrue(policy.canModify(note, owner));
        assertFalse(policy.canModify(note, other));
    }
}
