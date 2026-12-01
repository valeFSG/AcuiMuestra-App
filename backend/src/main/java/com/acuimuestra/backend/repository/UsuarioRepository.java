package com.acuimuestra.backend.repository;

import com.acuimuestra.backend.model.Rol;
import com.acuimuestra.backend.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByNombreUsuario(String nombreUsuario);

    List<Usuario> findByRol(Rol rol);
}
