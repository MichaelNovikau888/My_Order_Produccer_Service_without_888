package com.example.AsinchronOrder.service;

import com.example.AsinchronOrder.dto.UserResponse;
import com.example.AsinchronOrder.model.Role;
import com.example.AsinchronOrder.model.User;
import com.example.AsinchronOrder.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
    }

    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers() {
        return userRepository.findAll().stream()
                .map(this::convertToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public UserResponse getUserById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + id));
        return convertToResponse(user);
    }

    @Transactional
    public UserResponse updateUserRoles(Long userId, Set<Role> roles) {
        log.info("Обновление ролей пользователя ID: {}", userId);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + userId));

        user.setRoles(new HashSet<>(roles));
        userRepository.save(user);

        log.info("Роли обновлены: {} -> {}", user.getUsername(), roles);
        return convertToResponse(user);
    }

    @Transactional
    public UserResponse addRole(Long userId, Role role) {
        log.info("Добавление роли {} пользователю ID: {}", role, userId);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + userId));

        Set<Role> roles = new HashSet<>(user.getRoles());
        if (roles.add(role)) {
            user.setRoles(roles);
            userRepository.save(user);
            log.info("Роль добавлена: {} -> {}", user.getUsername(), role);
        } else {
            log.info("Роль {} уже есть у пользователя {}", role, user.getUsername());
        }

        return convertToResponse(user);
    }

    @Transactional
    public UserResponse removeRole(Long userId, Role role) {
        log.info("Удаление роли {} у пользователя ID: {}", role, userId);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + userId));

        Set<Role> roles = new HashSet<>(user.getRoles());
        if (roles.remove(role)) {
            if (roles.isEmpty()) {
                throw new IllegalStateException("Невозможно удалить последнюю роль пользователя. Должна остаться хотя бы одна роль.");
            }
            user.setRoles(roles);
            userRepository.save(user);
            log.info("Роль удалена: {} -> осталось {}", user.getUsername(), roles);
        } else {
            log.info("Роль {} не была у пользователя {}", role, user.getUsername());
        }

        return convertToResponse(user);
    }

    @Transactional
    public UserResponse disableUser(Long userId) {
        log.info("Блокировка пользователя ID: {}", userId);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + userId));

        user.setEnabled(false);
        userRepository.save(user);

        log.info("Пользователь заблокирован: {}", user.getUsername());
        return convertToResponse(user);
    }

    @Transactional
    public UserResponse enableUser(Long userId) {
        log.info("Разблокировка пользователя ID: {}", userId);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + userId));

        user.setEnabled(true);
        userRepository.save(user);

        log.info("Пользователь разблокирован: {}", user.getUsername());
        return convertToResponse(user);
    }

    @Transactional
    public void deleteUser(Long userId) {
        log.info("Удаление пользователя ID: {}", userId);

        if (!userRepository.existsById(userId)) {
            throw new RuntimeException("User not found with id: " + userId);
        }

        userRepository.deleteById(userId);
        log.info("Пользователь с ID {} успешно удалён", userId);
    }

    private UserResponse convertToResponse(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .roles(Set.copyOf(user.getRoles())) // безопасная копия
                .enabled(user.isEnabled())
                .createdAt(user.getCreatedAt())
                .build();
    }
}