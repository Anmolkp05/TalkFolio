package com.talkfolio.entry;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EntryRepository extends JpaRepository<Entry, Long> {

    List<Entry> findByUserIdOrderByEntryDateDescIdDesc(Long userId);

    List<Entry> findByUserIdAndTypeOrderByEntryDateDescIdDesc(Long userId, EntryType type);

    List<Entry> findByUserIdAndIsPublicTrueOrderByEntryDateDescIdDesc(Long userId);

    List<Entry> findByUserIdAndTypeAndIsPublicTrueOrderByEntryDateDescIdDesc(Long userId, EntryType type);

    // Look up by id AND owner, so one user can never touch another user's entry
    Optional<Entry> findByIdAndUserId(Long id, Long userId);
}
