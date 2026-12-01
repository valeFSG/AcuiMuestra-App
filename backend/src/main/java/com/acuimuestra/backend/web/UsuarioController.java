package com.acuimuestra.backend.web;

import com.acuimuestra.backend.dto.TokenRequest;
import com.acuimuestra.backend.model.Usuario;
import com.acuimuestra.backend.repository.UsuarioRepository;
import com.acuimuestra.backend.service.NotificacionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/usuarios")
@Tag(name = "Usuarios", description = "Usuarios ficticios y sus roles")
public class UsuarioController {

    private static final String USUARIO = "X-Usuario";

    private final UsuarioRepository usuarios;
    private final NotificacionService notificaciones;

    public UsuarioController(UsuarioRepository usuarios, NotificacionService notificaciones) {
        this.usuarios = usuarios;
        this.notificaciones = notificaciones;
    }

    @GetMapping
    @Operation(summary = "Lista los usuarios ficticios con su rol")
    public List<Usuario> listar() {
        return usuarios.findAll();
    }

    @PostMapping("/token")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Registra el token de notificaciones push del celular del usuario")
    public void registrarToken(@RequestHeader(value = USUARIO, required = false) String usuario,
                               @Valid @RequestBody TokenRequest req) {
        notificaciones.registrarToken(usuario, req.token());
    }
}
