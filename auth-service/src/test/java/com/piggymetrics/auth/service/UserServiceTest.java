package com.piggymetrics.auth.service;

import com.piggymetrics.auth.domain.User;
import com.piggymetrics.auth.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

public class UserServiceTest {

	private AutoCloseable mocks;

	@InjectMocks
	private UserServiceImpl userService;

	@Mock
	private UserRepository repository;

	@BeforeEach
	public void setup() {
		mocks = MockitoAnnotations.openMocks(this);
	}

	@Test
	public void shouldCreateUser() {

		User user = new User();
		user.setUsername("name");
		user.setPassword("password");

		userService.create(user);
		verify(repository, times(1)).save(user);
	}

	@Test
	public void shouldFailWhenUserAlreadyExists() {
		assertThrows(IllegalArgumentException.class, () -> {

			User user = new User();
			user.setUsername("name");
			user.setPassword("password");

			when(repository.findById(user.getUsername())).thenReturn(Optional.of(new User()));
			userService.create(user);
		});
	}

	@AfterEach
	void tearDown() throws Exception {
		mocks.close();
	}
}
