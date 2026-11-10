package vn.neu.edu.social.chat.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.neu.edu.social.chat.entity.MessageHidden;
import vn.neu.edu.social.chat.entity.MessageHiddenId;

public interface MessageHiddenRepository extends JpaRepository<MessageHidden, MessageHiddenId> {}
