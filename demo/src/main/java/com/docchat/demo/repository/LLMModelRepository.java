package com.docchat.demo.repository;

import com.docchat.demo.entity.LLMModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LLMModelRepository extends JpaRepository<LLMModel, Long> {

    Optional<LLMModel> findByName(String name);

    List<LLMModel> findByModelType(LLMModel.ModelType modelType);

    List<LLMModel> findByProvider(String provider);

    List<LLMModel> findByIsActive(Boolean isActive);

    boolean existsByName(String name);
}
