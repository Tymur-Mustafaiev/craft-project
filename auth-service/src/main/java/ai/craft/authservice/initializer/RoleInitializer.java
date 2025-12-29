package ai.craft.authservice.initializer;

import ai.craft.authservice.entity.Role;
import ai.craft.authservice.enums.RoleName;
import ai.craft.authservice.repository.RoleRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class RoleInitializer implements CommandLineRunner {

    private final RoleRepository roleRepository;

    public RoleInitializer(RoleRepository roleRepository) {
        this.roleRepository = roleRepository;
    }

    @Override
    public void run(String... args) throws Exception {
        for (RoleName roleName : RoleName.values()) {
            if (roleRepository.findByName(roleName.name()).isEmpty()) {
                Role role = new Role();
                role.setName(roleName.name());
                roleRepository.save(role);
            }
        }
    }
}