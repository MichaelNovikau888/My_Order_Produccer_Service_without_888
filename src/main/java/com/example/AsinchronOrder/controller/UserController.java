package com.example.AsinchronOrder.controller;

import com.example.AsinchronOrder.dto.UserResponse;
import com.example.AsinchronOrder.model.Role;
import com.example.AsinchronOrder.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    /**
     * Получение списка всех пользователей (ADMIN, DIRECTOR)
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'DIRECTOR')")
    public ResponseEntity<List<UserResponse>> getAllUsers(Authentication authentication) {
        log.info("📋 {} запрашивает список всех пользователей", authentication.getName());
        return ResponseEntity.ok(userService.getAllUsers());
    }

    /**
     * Получение пользователя по ID (ADMIN, DIRECTOR)
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'DIRECTOR')")
    public ResponseEntity<UserResponse> getUserById(
            @PathVariable Long id,
            Authentication authentication) {

        log.info("🔍 {} запрашивает пользователя ID: {}", authentication.getName(), id);
        return ResponseEntity.ok(userService.getUserById(id));
    }

    /**
     * Назначение/изменение ролей пользователя (только DIRECTOR)
     */
    @PutMapping("/{id}/roles")
    @PreAuthorize("hasRole('DIRECTOR')")
    public ResponseEntity<Map<String, Object>> updateUserRoles(
            @PathVariable Long id,
            @RequestBody Set<Role> roles,
            Authentication authentication) {

        log.info("🔧 DIRECTOR {} изменяет роли пользователя ID: {} -> {}",
                authentication.getName(), id, roles);

        UserResponse updatedUser = userService.updateUserRoles(id, roles);

        Map<String, Object> response = new HashMap<>();
        response.put("userId", id);
        response.put("username", updatedUser.getUsername());
        response.put("roles", updatedUser.getRoles());
        response.put("message", "Роли обновлены");
        response.put("updatedBy", authentication.getName());

        return ResponseEntity.ok(response);
    }

    /**
     * Добавление роли пользователю (только DIRECTOR)
     */
    @PostMapping("/{id}/roles/add")
    @PreAuthorize("hasRole('DIRECTOR')")
    public ResponseEntity<Map<String, Object>> addRoleToUser(
            @PathVariable Long id,
            @RequestBody Role role,
            Authentication authentication) {

        log.info("➕ DIRECTOR {} добавляет роль {} пользователю ID: {}",
                authentication.getName(), role, id);

        UserResponse updatedUser = userService.addRole(id, role);

        Map<String, Object> response = new HashMap<>();
        response.put("userId", id);
        response.put("username", updatedUser.getUsername());
        response.put("roles", updatedUser.getRoles());
        response.put("message", "Роль добавлена");
        response.put("updatedBy", authentication.getName());

        return ResponseEntity.ok(response);
    }

    /**
     * Удаление роли у пользователя (только DIRECTOR)
     */
    @DeleteMapping("/{id}/roles/remove")
    @PreAuthorize("hasRole('DIRECTOR')")
    public ResponseEntity<Map<String, Object>> removeRoleFromUser(
            @PathVariable Long id,
            @RequestBody Role role,
            Authentication authentication) {

        log.info("➖ DIRECTOR {} удаляет роль {} у пользователя ID: {}",
                authentication.getName(), role, id);

        UserResponse updatedUser = userService.removeRole(id, role);

        Map<String, Object> response = new HashMap<>();
        response.put("userId", id);
        response.put("username", updatedUser.getUsername());
        response.put("roles", updatedUser.getRoles());
        response.put("message", "Роль удалена");
        response.put("updatedBy", authentication.getName());

        return ResponseEntity.ok(response);
    }

    /**
     * Удаление пользователя (ADMIN, DIRECTOR)
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'DIRECTOR')")
    public ResponseEntity<Map<String, String>> deleteUser(
            @PathVariable Long id,
            Authentication authentication) {

        log.info("🗑️ {} удаляет пользователя ID: {}", authentication.getName(), id);

        userService.deleteUser(id);

        Map<String, String> response = new HashMap<>();
        response.put("userId", id.toString());
        response.put("message", "Пользователь удален");
        response.put("deletedBy", authentication.getName());

        return ResponseEntity.ok(response);
    }

    /**
     * Блокировка пользователя (ADMIN, DIRECTOR)
     */
    @PutMapping("/{id}/disable")
    @PreAuthorize("hasAnyRole('ADMIN', 'DIRECTOR')")
    public ResponseEntity<Map<String, Object>> disableUser(
            @PathVariable Long id,
            Authentication authentication) {

        log.info("🚫 {} блокирует пользователя ID: {}", authentication.getName(), id);

        UserResponse user = userService.disableUser(id);

        Map<String, Object> response = new HashMap<>();
        response.put("userId", id);
        response.put("username", user.getUsername());
        response.put("enabled", user.isEnabled());
        response.put("message", "Пользователь заблокирован");
        response.put("updatedBy", authentication.getName());

        return ResponseEntity.ok(response);
    }

    /**
     * Разблокировка пользователя (ADMIN, DIRECTOR)
     */
    @PutMapping("/{id}/enable")
    @PreAuthorize("hasAnyRole('ADMIN', 'DIRECTOR')")
    public ResponseEntity<Map<String, Object>> enableUser(
            @PathVariable Long id,
            Authentication authentication) {

        log.info("✅ {} разблокирует пользователя ID: {}", authentication.getName(), id);

        UserResponse user = userService.enableUser(id);

        Map<String, Object> response = new HashMap<>();
        response.put("userId", id);
        response.put("username", user.getUsername());
        response.put("enabled", user.isEnabled());
        response.put("message", "Пользователь разблокирован");
        response.put("updatedBy", authentication.getName());

        return ResponseEntity.ok(response);
    }
}