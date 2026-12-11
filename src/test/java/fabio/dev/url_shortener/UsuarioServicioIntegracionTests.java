package fabio.dev.url_shortener;

import fabio.dev.url_shortener.dtos.UsuarioRespuesta;
import fabio.dev.url_shortener.modelos.Usuario;
import fabio.dev.url_shortener.repositorios.UrlRepositorio;
import fabio.dev.url_shortener.repositorios.UsuarioRepositorio;
import fabio.dev.url_shortener.servicios.UsuarioServicio;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
@Transactional
class UsuarioServicioIntegracionTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

    @Autowired
    private UsuarioServicio usuarioServicio;

    @Autowired
    private UsuarioRepositorio usuarioRepositorio;

    @Autowired
    private UrlRepositorio urlRepositorio;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    @DisplayName("Registrar usuario persiste el usuario real y retorna el dto sin contraseña")
    void registrarUsuario_deberiaPersistirYRetornarDto() {

        String email = "registro-integracion@test.com";
        String password = "Test1234!";

        UsuarioRespuesta respuesta = usuarioServicio.registrarUsuario(email, password);

        assertNotNull(respuesta.id());
        assertEquals(email, respuesta.email());
        assertEquals("ROLE_USER", respuesta.role());
        assertTrue(respuesta.enabled());

        Usuario guardado = usuarioRepositorio.findByEmail(email).orElseThrow();
        assertEquals(email, guardado.getEmail());
        assertNotEquals(password, guardado.getPassword());
        assertTrue(passwordEncoder.matches(password, guardado.getPassword()));
        assertEquals("ROLE_USER", guardado.getRole());
        assertTrue(guardado.getEnabled());
    }

    @Test
    @DisplayName("Registrar un email duplicado no crea otro usuario")
    void registrarUsuario_conEmailDuplicado_noDeberiaPersistir() {

        String email = "duplicado-integracion@test.com";
        usuarioServicio.registrarUsuario(email, "Test1234!");

        assertThrows(IllegalArgumentException.class,
                () -> usuarioServicio.registrarUsuario(email, "Otra1234!"));

        assertEquals(1, usuarioRepositorio.findAll().stream()
                .filter(usuario -> email.equals(usuario.getEmail()))
                .count());
    }

    @Test
    @DisplayName("Eliminar usuario propio elimina tambien sus URLs")
    void eliminarUsuarioPropio_deberiaEliminarUrlsAsociadas() {

        String email = "con-urls@test.com";
        Usuario usuario = new Usuario();
        usuario.setEmail(email);
        usuario.setPassword(passwordEncoder.encode("Test1234!"));
        usuario.setRole("ROLE_USER");
        usuario.setEnabled(true);
        usuario = usuarioRepositorio.saveAndFlush(usuario);

        fabio.dev.url_shortener.modelos.Url url1 = new fabio.dev.url_shortener.modelos.Url();
        url1.setOriginalUrl("https://uno.com");
        url1.setSlug("uno111");
        url1.setUsuario(usuario);
        url1.setFechaRegistro(fabio.dev.url_shortener.modelos.Url.GenerarTimestamp());
        url1.setFechaModificacion(fabio.dev.url_shortener.modelos.Url.GenerarTimestamp());
        url1.setClicks(0L);

        fabio.dev.url_shortener.modelos.Url url2 = new fabio.dev.url_shortener.modelos.Url();
        url2.setOriginalUrl("https://dos.com");
        url2.setSlug("dos222");
        url2.setUsuario(usuario);
        url2.setFechaRegistro(fabio.dev.url_shortener.modelos.Url.GenerarTimestamp());
        url2.setFechaModificacion(fabio.dev.url_shortener.modelos.Url.GenerarTimestamp());
        url2.setClicks(0L);

        urlRepositorio.saveAndFlush(url1);
        urlRepositorio.saveAndFlush(url2);

        Long usuarioId = usuario.getId();
        usuarioServicio.eliminarUsuario(usuarioId, email);

        assertFalse(usuarioRepositorio.existsById(usuarioId));
        assertTrue(urlRepositorio.findAll().stream().noneMatch(u -> u.getUsuario().getId().equals(usuarioId)));
    }

    @Test
    @DisplayName("Actualizar usuario propio persiste nuevo email y contraseña codificada")
    void actualizarUsuarioPropio_deberiaPersistirCambios() {

        String email = "actualizar@test.com";
        Usuario usuario = new Usuario();
        usuario.setEmail(email);
        usuario.setPassword(passwordEncoder.encode("Test1234!"));
        usuario.setRole("ROLE_USER");
        usuario.setEnabled(true);
        usuario = usuarioRepositorio.saveAndFlush(usuario);

        UsuarioRespuesta respuesta = usuarioServicio.actualizarUsuario(
                usuario.getId(),
                new fabio.dev.url_shortener.dtos.ActualizarUsuarioSolicitud("nuevo-email@test.com", "Nueva1234!"),
                email
        );

        assertEquals(usuario.getId(), respuesta.id());
        assertEquals("nuevo-email@test.com", respuesta.email());
        assertEquals("ROLE_USER", respuesta.role());
        assertTrue(respuesta.enabled());

        Usuario guardado = usuarioRepositorio.findById(usuario.getId()).orElseThrow();
        assertEquals("nuevo-email@test.com", guardado.getEmail());
        assertTrue(passwordEncoder.matches("Nueva1234!", guardado.getPassword()));
    }

    @Test
    @DisplayName("Actualizar usuario con email duplicado no modifica el usuario")
    void actualizarUsuarioConEmailDuplicado_noDeberiaPersistir() {

        Usuario existente = new Usuario();
        existente.setEmail("existente@test.com");
        existente.setPassword(passwordEncoder.encode("Test1234!"));
        existente.setRole("ROLE_USER");
        existente.setEnabled(true);
        usuarioRepositorio.saveAndFlush(existente);

        Usuario usuario = new Usuario();
        usuario.setEmail("owner@test.com");
        usuario.setPassword(passwordEncoder.encode("Test1234!"));
        usuario.setRole("ROLE_USER");
        usuario.setEnabled(true);
        usuario = usuarioRepositorio.saveAndFlush(usuario);

        Long id = usuario.getId();
        assertThrows(IllegalArgumentException.class,
                () -> usuarioServicio.actualizarUsuario(id, new fabio.dev.url_shortener.dtos.ActualizarUsuarioSolicitud("existente@test.com", null), "owner@test.com"));

        Usuario guardado = usuarioRepositorio.findById(id).orElseThrow();
        assertEquals("owner@test.com", guardado.getEmail());
    }

}
