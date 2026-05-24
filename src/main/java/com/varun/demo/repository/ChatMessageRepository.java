package com.varun.demo.repository;

import com.varun.demo.model.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    List<ChatMessage> findBySessionIdOrderByTimestampAsc(String sessionId);

    @Query("SELECT DISTINCT m.sessionId FROM ChatMessage m")
    List<String> findDistinctSessionIds();

    @org.springframework.transaction.annotation.Transactional
    void deleteBySessionId(String sessionId);
}
