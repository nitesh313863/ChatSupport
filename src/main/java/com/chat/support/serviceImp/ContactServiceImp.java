package com.chat.support.serviceImp;

import com.chat.support.constant.ApplicationConstant;
import com.chat.support.dto.request.AddContactRequestDto;
import com.chat.support.dto.request.BlockUserRequestDto;
import com.chat.support.dto.response.ContactResponseDto;
import com.chat.support.dto.response.ResponseModel;
import com.chat.support.dto.response.UserDTO;
import com.chat.support.entities.BlockedUser;
import com.chat.support.entities.User;
import com.chat.support.entities.UserContact;
import com.chat.support.exception.ApisException;
import com.chat.support.repo.BlockedUserRepository;
import com.chat.support.repo.UserContactRepository;
import com.chat.support.repo.UserRepository;
import com.chat.support.service.ContactService;
import org.springframework.data.redis.core.RedisTemplate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static com.chat.support.dto.response.ResponseModel.*;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ContactServiceImp implements ContactService {

    private final UserRepository userRepository;
    private final UserContactRepository userContactRepository;
    private final BlockedUserRepository blockedUserRepository;
    private final RedisTemplate<String, String> redisTemplate;

    private final TransactionTemplate transactionTemplate;



    @Override
    @Transactional
    public Mono<ResponseModel<Object>> addContact(
            AddContactRequestDto req,
            User currentUser) {

        return Mono.fromCallable(() -> {
                    final String traceId = generateTraceId();
                    MDC.put("traceId", traceId);
                    final long startTime = System.currentTimeMillis();

                    try {
                        log.info("[ADD-CONTACT-START] user={} phone={} traceId={}",
                                currentUser.getId(),
                                maskPhoneNumber(req.getContactPhone()),
                                traceId);

                        validateRequest(req);

                        User contactUser = userRepository.findByPhone(req.getContactPhone())
                                .orElseThrow(() -> {
                                    log.warn("[CONTACT-NOT-FOUND] phone={} user={} traceId={}",
                                            maskPhoneNumber(req.getContactPhone()),
                                            currentUser.getId(),
                                            traceId);
                                    return new ApisException(
                                            "Contact user not found",
                                            ApplicationConstant.NOT_FOUND_CODE
                                    );
                                });

                        validateSelfAddition(currentUser, contactUser, traceId);
                        validateDuplicateContact(currentUser, contactUser, traceId);

                        UserContact contact = createUserContact(currentUser, contactUser);
                        userContactRepository.save(contact);

                        long duration = System.currentTimeMillis() - startTime;
                        log.info("[ADD-CONTACT-SUCCESS] user={} contactId={} duration={}ms traceId={}",
                                currentUser.getId(),
                                contactUser.getId(),
                                duration,
                                traceId);

                        return ResponseModel.success(
                                "Contact added successfully",
                                null
                        );

                    } catch (ApisException e) {
                        long duration = System.currentTimeMillis() - startTime;
                        log.error("[ADD-CONTACT-ERROR] user={} phone={} error={} duration={}ms traceId={}",
                                currentUser.getId(),
                                maskPhoneNumber(req.getContactPhone()),
                                e.getMessage(),
                                duration,
                                traceId,
                                e);
                        throw e;
                    } catch (Exception e) {
                        long duration = System.currentTimeMillis() - startTime;
                        log.error("[ADD-CONTACT-UNEXPECTED-ERROR] user={} phone={} error={} duration={}ms traceId={}",
                                currentUser.getId(),
                                maskPhoneNumber(req.getContactPhone()),
                                e.getMessage(),
                                duration,
                                traceId,
                                e);
                        throw new ApisException(
                                "Failed to add contact",
                                ApplicationConstant.EXTERNAL_SERVICE_ERROR
                        );
                    } finally {
                        MDC.clear();
                    }
                })
                .subscribeOn(Schedulers.boundedElastic())
                .timeout(Duration.ofSeconds(30), Mono.error(() -> {
                    log.error("[ADD-CONTACT-TIMEOUT] user={}", currentUser.getId());
                    return new ApisException(
                            "Request timeout",
                            ApplicationConstant.REQUEST_TIMEOUT_CODE
                    );
                }));
    }

    @Override
    public Mono<ResponseModel<List<ContactResponseDto>>> getMyContacts(User currentUser) {

        return Mono.fromCallable(() -> {

            log.info("[GET-CONTACTS] user={}", currentUser.getId());

            List<ContactResponseDto> contacts =
                    userContactRepository.findAllByOwnerWithContact(currentUser)
                            .stream()
                            .map(contact -> {
                                ContactResponseDto dto = new ContactResponseDto();
                                dto.setId(contact.getId());
                                dto.setContactId(contact.getContact().getId());
                                dto.setContactName(contact.getContact().getName());
                                dto.setContactPhone(contact.getContact().getPhone());
                                dto.setAddedDate(contact.getCreateDateTime());
                                dto.setProfileImage(contact.getContact().getProfileImage());
                                return dto;
                            })
                            .toList();

            if (contacts.isEmpty()) {
                throw new ApisException(
                        "Contacts not present",
                        ApplicationConstant.NOT_FOUND_CODE
                );
            }

            return ResponseModel.success(
                    "Contacts fetched successfully",
                    contacts
            );

        }).subscribeOn(Schedulers.boundedElastic());
    }


    @Override
    @Transactional
    public Mono<ResponseModel<Object>> blockUser(
            BlockUserRequestDto req,
            User currentUser) {

        return Mono.fromCallable(() -> {
                    final String traceId = generateTraceId();
                    MDC.put("traceId", traceId);
                    final long startTime = System.currentTimeMillis();

                    try {
                        log.info("[BLOCK-USER-START] user={} blockedUser={} traceId={}",
                                currentUser.getId(),
                                req.getBlockedUserId(),
                                traceId);

                        validateBlockRequest(req);

                        User blockedUser = userRepository.findById(req.getBlockedUserId())
                                .orElseThrow(() -> {
                                    log.warn("[USER-NOT-FOUND-FOR-BLOCK] userId={} requestedBy={} traceId={}",
                                            req.getBlockedUserId(),
                                            currentUser.getId(),
                                            traceId);
                                    return new ApisException(
                                            "User not found",
                                            ApplicationConstant.NOT_FOUND_CODE
                                    );
                                });

                        validateSelfBlock(currentUser, blockedUser, traceId);
                        validateDuplicateBlock(currentUser, blockedUser, traceId);

                        BlockedUser blocked = createBlockedUser(currentUser, blockedUser);
                        blockedUserRepository.save(blocked);

                        // Optional: Remove from contacts if exists
                        userContactRepository.findByOwnerAndContact(currentUser, blockedUser)
                                .ifPresent(contact -> {
                                    log.debug("[REMOVE-FROM-CONTACTS-ON-BLOCK] user={} blockedUser={} traceId={}",
                                            currentUser.getId(),
                                            blockedUser.getId(),
                                            traceId);
                                    userContactRepository.delete(contact);
                                });

                        long duration = System.currentTimeMillis() - startTime;
                        log.info("[BLOCK-USER-SUCCESS] user={} blockedUser={} duration={}ms traceId={}",
                                currentUser.getId(),
                                blockedUser.getId(),
                                duration,
                                traceId);

                        return ResponseModel.success(
                                "User blocked successfully",
                                null
                        );

                    } catch (ApisException e) {
                        long duration = System.currentTimeMillis() - startTime;
                        log.error("[BLOCK-USER-ERROR] user={} blockedUser={} error={} duration={}ms traceId={}",
                                currentUser.getId(),
                                req.getBlockedUserId(),
                                e.getMessage(),
                                duration,
                                traceId,
                                e);
                        throw e;
                    } catch (Exception e) {
                        long duration = System.currentTimeMillis() - startTime;
                        log.error("[BLOCK-USER-UNEXPECTED-ERROR] user={} blockedUser={} error={} duration={}ms traceId={}",
                                currentUser.getId(),
                                req.getBlockedUserId(),
                                e.getMessage(),
                                duration,
                                traceId,
                                e);
                        throw new ApisException(
                                "Failed to block user",
                                ApplicationConstant.EXTERNAL_SERVICE_ERROR
                        );
                    } finally {
                        MDC.clear();
                    }
                })
                .subscribeOn(Schedulers.boundedElastic())
                .timeout(Duration.ofSeconds(30), Mono.error(() -> {
                    log.error("[BLOCK-USER-TIMEOUT] user={}", currentUser.getId());
                    return new ApisException(
                            "Request timeout",
                            ApplicationConstant.REQUEST_TIMEOUT_CODE
                    );
                }));
    }

    @Override
    @Transactional
    public Mono<ResponseModel<Object>> unblockUser(
            Long blockedUserId,
            User currentUser) {

        return Mono.fromCallable(() -> {
                    final String traceId = generateTraceId();
                    MDC.put("traceId", traceId);
                    final long startTime = System.currentTimeMillis();

                    try {
                        log.info("[UNBLOCK-USER-START] user={} blockedUser={} traceId={}",
                                currentUser.getId(),
                                blockedUserId,
                                traceId);

                        if (blockedUserId == null) {
                            throw new ApisException(
                                    "Blocked user ID is required",
                                    ApplicationConstant.BAD_REQUEST_CODE
                            );
                        }

                        User blockedUser = userRepository.findById(blockedUserId)
                                .orElseThrow(() -> {
                                    log.warn("[USER-NOT-FOUND-FOR-UNBLOCK] userId={} requestedBy={} traceId={}",
                                            blockedUserId,
                                            currentUser.getId(),
                                            traceId);
                                    return new ApisException(
                                            "User not found",
                                            ApplicationConstant.NOT_FOUND_CODE
                                    );
                                });

                        BlockedUser blocked = blockedUserRepository
                                .findByUserAndBlockedUser(currentUser, blockedUser)
                                .orElseThrow(() -> {
                                    log.warn("[USER-NOT-BLOCKED] userId={} blockedBy={} traceId={}",
                                            blockedUserId,
                                            currentUser.getId(),
                                            traceId);
                                    return new ApisException(
                                            "User not blocked",
                                            ApplicationConstant.NOT_FOUND_CODE
                                    );
                                });

                        blockedUserRepository.delete(blocked);

                        long duration = System.currentTimeMillis() - startTime;
                        log.info("[UNBLOCK-USER-SUCCESS] user={} blockedUser={} duration={}ms traceId={}",
                                currentUser.getId(),
                                blockedUser.getId(),
                                duration,
                                traceId);

                        return ResponseModel.success(
                                "User unblocked successfully",
                                null
                        );

                    } catch (ApisException e) {
                        long duration = System.currentTimeMillis() - startTime;
                        log.error("[UNBLOCK-USER-ERROR] user={} blockedUser={} error={} duration={}ms traceId={}",
                                currentUser.getId(),
                                blockedUserId,
                                e.getMessage(),
                                duration,
                                traceId,
                                e);
                        throw e;
                    } catch (Exception e) {
                        long duration = System.currentTimeMillis() - startTime;
                        log.error("[UNBLOCK-USER-UNEXPECTED-ERROR] user={} blockedUser={} error={} duration={}ms traceId={}",
                                currentUser.getId(),
                                blockedUserId,
                                e.getMessage(),
                                duration,
                                traceId,
                                e);
                        throw new ApisException(
                                "Failed to unblock user",
                                ApplicationConstant.EXTERNAL_SERVICE_ERROR
                        );
                    } finally {
                        MDC.clear();
                    }
                })
                .subscribeOn(Schedulers.boundedElastic())
                .timeout(Duration.ofSeconds(30), Mono.error(() -> {
                    log.error("[UNBLOCK-USER-TIMEOUT] user={}", currentUser.getId());
                    return new ApisException(
                            "Request timeout",
                            ApplicationConstant.REQUEST_TIMEOUT_CODE
                    );
                }));
    }

    @Override
    public Mono<ResponseModel<List<UserDTO>>> getMyBlockUser(User currentUser) {

        return Mono.fromCallable(() ->
                transactionTemplate.execute(status -> {

                    log.info("[GET-BLOCKED-USERS] user={}", currentUser.getId());

                    List<UserDTO> blockedUsers =
                            blockedUserRepository.findAllByUser(currentUser)
                                    .stream()
                                    .map(b -> {
                                        User u = b.getBlockedUser(); // LAZY OK now
                                        return UserDTO.builder()
                                                .id(u.getId())
                                                .name(u.getName())
                                                .phone(u.getPhone())
                                                .email(u.getEmail())
                                                .status(u.getStatus())
                                                .lastSeen(u.getLastSeen())
                                                .profileImage(u.getProfileImage())
                                                .bio(u.getBio())
                                                .address(u.getAddress())
                                                .gender(u.getGender())
                                                .dateOfBirth(u.getDateOfBirth())
                                                .build();
                                    })
                                    .toList();

                    if (blockedUsers.isEmpty()) {
                        throw new ApisException(
                                "Blocked user not present",
                                ApplicationConstant.NOT_FOUND_CODE
                        );
                    }

                    return new ResponseModel<>(
                            "Blocked users fetched successfully",
                            ApplicationConstant.SUCCESS_CODE,
                            ApplicationConstant.SUCCESS,
                            true,
                            blockedUsers
                    );
                })
        ).subscribeOn(Schedulers.boundedElastic());
    }

    // Helper Methods
    private String generateTraceId() {
        return "TRACE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private String maskPhoneNumber(String phone) {
        if (phone == null || phone.length() < 4) {
            return "***";
        }
        return "***" + phone.substring(phone.length() - 4);
    }

    private void validateRequest(AddContactRequestDto req) {
        if (req == null || req.getContactPhone() == null || req.getContactPhone().trim().isEmpty()) {
            throw new ApisException(
                    "Phone number is required",
                    ApplicationConstant.BAD_REQUEST_CODE
            );
        }
    }

    private void validateBlockRequest(BlockUserRequestDto req) {
        if (req == null || req.getBlockedUserId() == null) {
            throw new ApisException(
                    "Blocked user ID is required",
                    ApplicationConstant.BAD_REQUEST_CODE
            );
        }
    }

    private void validateSelfAddition(User currentUser, User contactUser, String traceId) {
        if (currentUser.getId().equals(contactUser.getId())) {
            log.warn("[SELF-ADDITION-ATTEMPT] user={} traceId={}",
                    currentUser.getId(),
                    traceId);
            throw new ApisException(
                    "You cannot add yourself as contact",
                    ApplicationConstant.BAD_REQUEST_CODE
            );
        }
    }

    private void validateSelfBlock(User currentUser, User blockedUser, String traceId) {
        if (currentUser.getId().equals(blockedUser.getId())) {
            log.warn("[SELF-BLOCK-ATTEMPT] user={} traceId={}",
                    currentUser.getId(),
                    traceId);
            throw new ApisException(
                    "You cannot block yourself",
                    ApplicationConstant.BAD_REQUEST_CODE
            );
        }
    }

    private void validateDuplicateContact(User currentUser, User contactUser, String traceId) {
        userContactRepository.findByOwnerAndContact(currentUser, contactUser)
                .ifPresent(c -> {
                    log.warn("[DUPLICATE-CONTACT] user={} contact={} traceId={}",
                            currentUser.getId(),
                            contactUser.getId(),
                            traceId);
                    throw new ApisException(
                            "Contact already added",
                            ApplicationConstant.CONFLICT
                    );
                });
    }

    private void validateDuplicateBlock(User currentUser, User blockedUser, String traceId) {
        blockedUserRepository.findByUserAndBlockedUser(currentUser, blockedUser)
                .ifPresent(b -> {
                    log.warn("[DUPLICATE-BLOCK] user={} blockedUser={} traceId={}",
                            currentUser.getId(),
                            blockedUser.getId(),
                            traceId);
                    throw new ApisException(
                            "User already blocked",
                            ApplicationConstant.CONFLICT
                    );
                });
    }

    private UserContact createUserContact(User owner, User contact) {
        UserContact userContact = new UserContact();
        userContact.setOwner(owner);
        userContact.setContact(contact);
        userContact.setCreateDateTime(new Date());
        return userContact;
    }

    private BlockedUser createBlockedUser(User user, User blockedUser) {
        BlockedUser blocked = new BlockedUser();
        blocked.setUser(user);
        blocked.setBlockedUser(blockedUser);
        blocked.setCreateDateTime(new Date());
        return blocked;
    }
}