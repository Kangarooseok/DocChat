package com.docchat.demo.repository;

import com.docchat.demo.entity.Document;
import com.docchat.demo.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DocumentRepository extends JpaRepository<Document, Long> {

    List<Document> findByUserOrderByCreatedAtDesc(User user);
}
