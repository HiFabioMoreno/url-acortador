package fabio.dev.url_shortener.controladores;

import fabio.dev.url_shortener.dtos.ActualizarUsuarioSolicitud;
import fabio.dev.url_shortener.dtos.UsuarioPerfilRespuesta;
import fabio.dev.url_shortener.dtos.UsuarioRespuesta;
import fabio.dev.url_shortener.servicios.UsuarioServicio;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
public class UsuarioControlador {

    private final UsuarioServicio usuarioServicio;

    public UsuarioControlador(UsuarioServicio usuarioServicio) {
        this.usuarioServicio = usuarioServicio;
    }

    @PostMapping("/registro/")
    public UsuarioRespuesta crearUsuario(String email, String password) {
        return this.usuarioServicio.registrarUsuario(email, password);
    }

    @GetMapping("/usuarios/me/")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<UsuarioPerfilRespuesta> obtenerUsuarioActual(Authentication authentication) {
        return ResponseEntity.ok(usuarioServicio.obtenerUsuarioActual(authentication.getName()));
    }

    @PatchMapping("/usuarios/{id}/")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<UsuarioRespuesta> actualizarUsuario(@PathVariable @Positive Long id,
                                                              @Valid @RequestBody ActualizarUsuarioSolicitud solicitud,
                                                              Authentication authentication) {
        return ResponseEntity.ok(usuarioServicio.actualizarUsuario(id, solicitud, authentication.getName()));
    }

    @DeleteMapping("/usuarios/{id}/")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<Void> eliminarUsuario(@PathVariable @Positive Long id, Authentication authentication) {
        usuarioServicio.eliminarUsuario(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }

}
