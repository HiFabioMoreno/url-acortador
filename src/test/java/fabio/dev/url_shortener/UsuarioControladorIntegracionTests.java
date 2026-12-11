package fabio.dev.url_shortener;

import fabio.dev.url_shortener.repositorios.UrlRepositorio;
import fabio.dev.url_shortener.repositorios.UsuarioRepositorio;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
@AutoConfigureMockMvc
@Transactional
class UsuarioControladorIntegracionTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepositorio usuarioRepositorio;

    @Autowired
    private UrlRepositorio urlRepositorio;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    @DisplayName("POST /registro/ sin sesion crea el usuario en la base de datos")
    void registrarUsuario_sinAutenticacion_deberiaPersistirUsuario() throws Exception {

        String email = "registro-publico@test.com";
        String password = "Test1234!";

        mockMvc.perform(post("/registro/")
                        .param("email", email)
                        .param("password", password))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("ROLE_USER"))
                .andExpect(jsonPath("$.enabled").value(true));

        var guardado = usuarioRepositorio.findByEmail(email).orElseThrow();
        assertNotEquals(password, guardado.getPassword());
        assertTrue(passwordEncoder.matches(password, guardado.getPassword()));
    }

    @Test
    @DisplayName("DELETE /usuarios/{id}/ elimina al usuario autenticado y sus URLs")
    void eliminarUsuario_autenticado_deberiaEliminarUsuarioYSusUrls() throws Exception {

        String email = "borrar@test.com";
        var usuario = new fabio.dev.url_shortener.modelos.Usuario();
        usuario.setEmail(email);
        usuario.setPassword(passwordEncoder.encode("Test1234!"));
        usuario.setRole("ROLE_USER");
        usuario.setEnabled(true);
        usuario = usuarioRepositorio.save(usuario);

        fabio.dev.url_shortener.modelos.Url url = new fabio.dev.url_shortener.modelos.Url();
        url.setOriginalUrl("https://ejemplo.com");
        url.setSlug("slug123");
        url.setUsuario(usuario);
        url.setFechaRegistro(fabio.dev.url_shortener.modelos.Url.GenerarTimestamp());
        url.setFechaModificacion(fabio.dev.url_shortener.modelos.Url.GenerarTimestamp());
        url.setClicks(0L);
        urlRepositorio.saveAndFlush(url);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/usuarios/" + usuario.getId() + "/")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user(email).roles("USER"))
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(status().isNoContent());

        assertTrue(usuarioRepositorio.findById(usuario.getId()).isEmpty());
        assertTrue(urlRepositorio.findAll().isEmpty());
    }

    @Test
    @DisplayName("DELETE /usuarios/{id}/ no permite borrar la cuenta de otro usuario")
    void eliminarUsuario_otroUsuario_deberiaRetornar404() throws Exception {

        var usuario1 = new fabio.dev.url_shortener.modelos.Usuario();
        usuario1.setEmail("duenio@test.com");
        usuario1.setPassword(passwordEncoder.encode("Test1234!"));
        usuario1.setRole("ROLE_USER");
        usuario1.setEnabled(true);
        usuario1 = usuarioRepositorio.save(usuario1);

        var usuario2 = new fabio.dev.url_shortener.modelos.Usuario();
        usuario2.setEmail("otro@test.com");
        usuario2.setPassword(passwordEncoder.encode("Test1234!"));
        usuario2.setRole("ROLE_USER");
        usuario2.setEnabled(true);
        usuario2 = usuarioRepositorio.save(usuario2);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/usuarios/" + usuario2.getId() + "/")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user(usuario1.getEmail()).roles("USER"))
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(status().isNotFound());

        assertTrue(usuarioRepositorio.existsById(usuario2.getId()));
    }

    @Test
    @DisplayName("PATCH /usuarios/{id}/ actualiza email y password del usuario autenticado")
    void actualizarUsuario_autenticado_deberiaActualizarUsuario() throws Exception {

        String email = "patch@test.com";
        var usuario = new fabio.dev.url_shortener.modelos.Usuario();
        usuario.setEmail(email);
        usuario.setPassword(passwordEncoder.encode("Test1234!"));
        usuario.setRole("ROLE_USER");
        usuario.setEnabled(true);
        usuario = usuarioRepositorio.saveAndFlush(usuario);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/usuarios/" + usuario.getId() + "/")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user(email).roles("USER"))
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "nuevo-patch@test.com",
                                  "password": "Nueva1234!"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(usuario.getId()))
                .andExpect(jsonPath("$.email").value("nuevo-patch@test.com"))
                .andExpect(jsonPath("$.role").value("ROLE_USER"))
                .andExpect(jsonPath("$.enabled").value(true));

        var guardado = usuarioRepositorio.findById(usuario.getId()).orElseThrow();
        assertTrue(passwordEncoder.matches("Nueva1234!", guardado.getPassword()));
    }

    @Test
    @DisplayName("PATCH /usuarios/{id}/ no permite actualizar la cuenta de otro usuario")
    void actualizarUsuario_otroUsuario_deberiaRetornar404() throws Exception {

        var usuario1 = new fabio.dev.url_shortener.modelos.Usuario();
        usuario1.setEmail("duenio-patch@test.com");
        usuario1.setPassword(passwordEncoder.encode("Test1234!"));
        usuario1.setRole("ROLE_USER");
        usuario1.setEnabled(true);
        usuario1 = usuarioRepositorio.save(usuario1);

        var usuario2 = new fabio.dev.url_shortener.modelos.Usuario();
        usuario2.setEmail("otro-patch@test.com");
        usuario2.setPassword(passwordEncoder.encode("Test1234!"));
        usuario2.setRole("ROLE_USER");
        usuario2.setEnabled(true);
        usuario2 = usuarioRepositorio.save(usuario2);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/usuarios/" + usuario2.getId() + "/")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user(usuario1.getEmail()).roles("USER"))
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "cambiado@test.com"
                                }
                                """))
                .andExpect(status().isNotFound());
    }

}
