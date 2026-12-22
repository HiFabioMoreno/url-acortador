package fabio.dev.url_shortener;

import fabio.dev.url_shortener.config.SecurityConfig;
import fabio.dev.url_shortener.controladores.UsuarioControlador;
import fabio.dev.url_shortener.dtos.ActualizarUsuarioSolicitud;
import fabio.dev.url_shortener.dtos.UsuarioRespuesta;
import fabio.dev.url_shortener.servicios.UsuarioServicio;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UsuarioControlador.class)
@Import(SecurityConfig.class)
class UsuarioControladorTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UsuarioServicio usuarioServicio;

    @Test
    @DisplayName("Registrar usuario sin autenticacion ni token CSRF esta permitido")
    void registrarUsuario_sinAutenticacion_deberiaCrearUsuario() throws Exception {

        when(usuarioServicio.registrarUsuario("nuevo@test.com", "Test1234!"))
                .thenReturn(new UsuarioRespuesta(1L, "nuevo@test.com", "ROLE_USER", true));

        mockMvc.perform(post("/registro/")
                        .param("email", "nuevo@test.com")
                        .param("password", "Test1234!"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.email").value("nuevo@test.com"))
                .andExpect(jsonPath("$.role").value("ROLE_USER"))
                .andExpect(jsonPath("$.enabled").value(true));

        verify(usuarioServicio).registrarUsuario("nuevo@test.com", "Test1234!");
    }

    @Test
    @DisplayName("Obtener el perfil autenticado debe retornar los datos del usuario")
    void obtenerPerfil_autenticado_deberiaRetornar200() throws Exception {

        when(usuarioServicio.obtenerPerfil("user@test.com"))
                .thenReturn(new UsuarioRespuesta(1L, "user@test.com", "ROLE_USER", true));

        mockMvc.perform(get("/usuarios/me")
                        .with(user("user@test.com").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.email").value("user@test.com"))
                .andExpect(jsonPath("$.role").value("ROLE_USER"))
                .andExpect(jsonPath("$.enabled").value(true));

        verify(usuarioServicio).obtenerPerfil("user@test.com");
    }

    @Test
    @DisplayName("Obtener el perfil sin autenticacion debe retornar 401")
    void obtenerPerfil_sinAutenticacion_deberiaRetornar401() throws Exception {

        mockMvc.perform(get("/usuarios/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Las demas rutas siguen requiriendo autenticacion")
    void acortador_sinAutenticacion_deberiaRechazarAcceso() throws Exception {

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/acortador/"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Eliminar usuario propio autenticado debe retornar 204")
    void eliminarUsuario_autenticado_deberiaRetornar204() throws Exception {

        mockMvc.perform(delete("/usuarios/1/")
                        .with(user("user@test.com").roles("USER"))
                        .with(csrf()))
                .andExpect(status().isNoContent());

        verify(usuarioServicio).eliminarUsuario(1L, "user@test.com");
    }

    @Test
    @DisplayName("Eliminar usuario sin autenticacion debe retornar 401")
    void eliminarUsuario_sinAutenticacion_deberiaRetornar401() throws Exception {

        mockMvc.perform(delete("/usuarios/1/")
                        .with(csrf()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Eliminar usuario ajeno debe retornar 404")
    void eliminarUsuario_ajeno_deberiaRetornar404() throws Exception {

        doThrow(new jakarta.persistence.EntityNotFoundException("Usuario no encontrado"))
                .when(usuarioServicio).eliminarUsuario(2L, "user@test.com");

        mockMvc.perform(delete("/usuarios/2/")
                        .with(user("user@test.com").roles("USER"))
                        .with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Actualizar usuario propio autenticado debe retornar 200 con DTO")
    void actualizarUsuario_autenticado_deberiaRetornar200() throws Exception {

        when(usuarioServicio.actualizarUsuario(1L, new ActualizarUsuarioSolicitud("nuevo@test.com", "Nueva1234!"), "user@test.com"))
                .thenReturn(new UsuarioRespuesta(1L, "nuevo@test.com", "ROLE_USER", true));

        mockMvc.perform(patch("/usuarios/1/")
                        .with(user("user@test.com").roles("USER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "nuevo@test.com",
                                  "password": "Nueva1234!"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.email").value("nuevo@test.com"))
                .andExpect(jsonPath("$.role").value("ROLE_USER"))
                .andExpect(jsonPath("$.enabled").value(true));

        verify(usuarioServicio).actualizarUsuario(1L, new ActualizarUsuarioSolicitud("nuevo@test.com", "Nueva1234!"), "user@test.com");
    }

    @Test
    @DisplayName("Actualizar usuario sin autenticacion debe retornar 401")
    void actualizarUsuario_sinAutenticacion_deberiaRetornar401() throws Exception {

        mockMvc.perform(patch("/usuarios/1/")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "nuevo@test.com"
                                }
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Actualizar usuario ajeno debe retornar 404")
    void actualizarUsuario_ajeno_deberiaRetornar404() throws Exception {

        doThrow(new jakarta.persistence.EntityNotFoundException("Usuario no encontrado"))
                .when(usuarioServicio).actualizarUsuario(2L, new ActualizarUsuarioSolicitud("nuevo@test.com", null), "user@test.com");

        mockMvc.perform(patch("/usuarios/2/")
                        .with(user("user@test.com").roles("USER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "nuevo@test.com"
                                }
                                """))
                .andExpect(status().isNotFound());
    }
}
