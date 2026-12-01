package top.egon.cola.archetype.source.web.application.user;

import top.egon.cola.archetype.source.web.application.context.OrganizationRequestContext;
import top.egon.cola.archetype.source.web.application.context.OrganizationRequestContextHolder;
import top.egon.cola.archetype.source.web.application.user.pojo.convertor.UserConverter;
import top.egon.cola.archetype.source.web.application.user.pojo.command.CreateUserCommand;
import top.egon.cola.archetype.source.web.application.user.manage.impl.UserManageImpl;
import top.egon.cola.archetype.source.web.common.enums.OrganizationFailureType;
import top.egon.cola.archetype.source.web.common.exception.OrganizationApplicationException;
import top.egon.cola.archetype.source.web.domain.service.CommandIdempotencyService;
import top.egon.cola.archetype.source.web.domain.service.OrganizationEventService;
import top.egon.cola.archetype.source.web.domain.user.entities.User;
import top.egon.cola.archetype.source.web.domain.user.enums.UserStatus;
import top.egon.cola.archetype.source.web.domain.user.service.UserDomainService;
import top.egon.cola.archetype.source.web.domain.user.vos.UserId;
import top.egon.cola.component.common.id.snowflake.SnowflakeIdGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import org.mapstruct.factory.Mappers;

@ExtendWith(MockitoExtension.class)
class UserManageImplTest {
    @BeforeAll
    static void bindTheProcessWideEngine() {
        SnowflakeIdGenerator.initialize(0L, Duration.ofMillis(5));
    }

    @Mock private UserDomainService userDomainService;
    @Mock private CommandIdempotencyService idempotency;
    @Mock private OrganizationEventService eventPublisher;

    @AfterEach void clearContext() { OrganizationRequestContextHolder.clear(); }

    @Test
    void checksTheDomainEmailBeforeSaving() {
        OrganizationRequestContextHolder.set(new OrganizationRequestContext(
                "admin-1", Set.of("ORGANIZATION_ADMIN"), "trace-1"));
        User user = new User(new UserId(2001L), "Mario", "mario@example.com", UserStatus.ACTIVE);
        when(userDomainService.existsByEmail("mario@example.com")).thenReturn(false);
        when(userDomainService.create(any(UserId.class), eq("Mario"), eq("  MARIO@EXAMPLE.COM "))).thenReturn(user);
        doReturn(user).when(userDomainService).save(any(User.class));
        when(idempotency.claim("create-user", "req-1")).thenReturn(true);
        UserManageImpl manage = new UserManageImpl(userDomainService,
                Mappers.getMapper(UserConverter.class), idempotency, eventPublisher);

        assertEquals(2001L, manage.createUser(
                new CreateUserCommand("req-1", "Mario", "  MARIO@EXAMPLE.COM ")).id());
        var calls = inOrder(userDomainService);
        calls.verify(userDomainService).create(any(UserId.class), eq("Mario"), eq("  MARIO@EXAMPLE.COM "));
        calls.verify(userDomainService).existsByEmail("mario@example.com");
        calls.verify(userDomainService).save(user);
    }

    @Test
    void refusesAnExistingCanonicalEmailWithoutSavingOrPublishing() {
        User candidate = new User(new UserId(2001L), "Mario", " MARIO@EXAMPLE.COM ", UserStatus.ACTIVE);
        when(userDomainService.create(any(UserId.class), eq("Mario"), eq(" MARIO@EXAMPLE.COM "))).thenReturn(candidate);
        when(userDomainService.existsByEmail("mario@example.com")).thenReturn(true);
        when(idempotency.claim("create-user", "req-conflict")).thenReturn(true);
        var manage = new UserManageImpl(userDomainService, Mappers.getMapper(UserConverter.class),
                idempotency, eventPublisher);

        var failure = assertThrows(OrganizationApplicationException.class, () -> manage.createUser(
                new CreateUserCommand("req-conflict", "Mario", " MARIO@EXAMPLE.COM ")));

        assertEquals(OrganizationFailureType.CONFLICT, failure.failureType());
        verify(userDomainService, never()).save(any());
        verify(idempotency).release("create-user", "req-conflict");
        verifyNoInteractions(eventPublisher);
    }
}
