package vn.neu.edu.social.file.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.neu.edu.social.file.entity.StoredFile;

public interface StoredFileRepository extends JpaRepository<StoredFile, Long> {}