package com.docchat.demo.repository;

import com.docchat.demo.entity.LLMList;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LLMListRepository extends JpaRepository<LLMList, Long> {

    Optional<LLMList> findByName(String name);

    List<LLMList> findByModelType(LLMList.ModelType modelType);

    List<LLMList> findByModelProvider(String modelProvider);

    boolean existsByName(String name);
}
