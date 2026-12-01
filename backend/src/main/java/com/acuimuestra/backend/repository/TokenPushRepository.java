package com.acuimuestra.backend.repository;

import com.acuimuestra.backend.model.TokenPush;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface TokenPushRepository extends JpaRepository<TokenPush, String> {
    List<TokenPush> findByUsuarioIn(Collection<String> usuarios);
}
