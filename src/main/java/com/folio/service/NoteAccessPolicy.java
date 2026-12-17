package com.folio.service;

import com.folio.model.Note;
import com.folio.model.NoteVisibility;
import com.folio.model.User;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class NoteAccessPolicy {

    /**
     * Checks whether a viewer can read a note according to visibility, group membership, and account privacy.
     */
    public boolean canView(Note note, User viewer, boolean isGroupMember, boolean isAcceptedFollower) {
        if (note == null || viewer == null || note.getOwner() == null) {
            return false;
        }
        if (isOwner(note, viewer)) {
            return true;
        }
        if (note.isArchived()) {
            return false;
        }
        NoteVisibility visibility = note.getVisibility();
        if (visibility == NoteVisibility.PRIVATE) {
            return false;
        }
        if (visibility == NoteVisibility.GROUP) {
            return note.getGroup() != null && isGroupMember;
        }
        // PUBLIC note: visible to all authenticated users if owner's account is public, or accepted followers if private
        return !note.getOwner().isPrivateAccount() || isAcceptedFollower;
    }

    public boolean canModify(Note note, User actor) {
        return isOwner(note, actor);
    }

    private boolean isOwner(Note note, User user) {
        return note != null
                && user != null
                && note.getOwner() != null
                && Objects.equals(note.getOwner().getId(), user.getId());
    }
}
