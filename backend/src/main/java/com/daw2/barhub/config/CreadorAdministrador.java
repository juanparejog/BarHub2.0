package com.daw2.barhub.config;

import com.daw2.barhub.auth.models.Role;
import com.daw2.barhub.auth.models.RoleEnum;
import com.daw2.barhub.auth.models.User;
import com.daw2.barhub.auth.repository.RoleRepository;
import com.daw2.barhub.auth.repository.UserRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;

/**
 * Crea el primer administrador de un local si todavia no hay ninguno. Lo usan los datos de demostracion
 * y el administrador inicial de un bar nuevo ({@link AdministradorInicial}).
 */
@Component
public class CreadorAdministrador {

    private final JdbcTemplate jdbc;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public CreadorAdministrador(JdbcTemplate jdbc, UserRepository userRepository, RoleRepository roleRepository,
                                PasswordEncoder passwordEncoder) {
        this.jdbc = jdbc;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public boolean hayAdministrador() {
        Integer admins = jdbc.queryForObject(
                "SELECT COUNT(*) FROM user_roles ur JOIN roles r ON r.id = ur.role_id WHERE r.name = 'ROLE_ADMIN'",
                Integer.class);
        return admins != null && admins > 0;
    }

    /** Lo crea con estos datos. Quien llama ya ha comprobado que no hay ninguno y que la contrasena vale. */
    public void crear(String usuario, String correo, String clave, String nombre, String apellido) {
        Role rolAdmin = roleRepository.findByName(RoleEnum.ROLE_ADMIN)
                .orElseThrow(() -> new IllegalStateException("Rol ROLE_ADMIN no encontrado"));
        User admin = new User();
        admin.setUsername(usuario);
        admin.setEmail(correo);
        admin.setPassword(passwordEncoder.encode(clave));
        admin.setNombre(nombre);
        admin.setApellido1(apellido);
        admin.setRoles(new HashSet<>(Set.of(rolAdmin)));
        userRepository.save(admin);
    }
}
