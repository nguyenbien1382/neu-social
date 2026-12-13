package vn.neu.edu.social.file.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.file.entity.StoredFile;

import java.util.Optional;

public interface StoredFileRepository extends JpaRepository<StoredFile, Long> {
    Optional<StoredFile> findByStoragePath(String storagePath);

    @Query(value = """
           SELECT EXISTS (SELECT 1 FROM profiles p WHERE p.avatar_url = :url)
               OR EXISTS (SELECT 1 FROM study_groups g WHERE g.avatar_url = :url AND g.status <> 'DELETED')
               OR EXISTS (SELECT 1 FROM conversations c WHERE c.avatar_url = :url)
           """, nativeQuery = true)
    boolean isAvatarUrlInUse(@Param("url") String url);

    @Query(value = """
           SELECT EXISTS (SELECT 1 FROM post_attachments pa WHERE pa.file_id = :fileId)
               OR EXISTS (SELECT 1 FROM comments cm WHERE cm.image_file_id = :fileId)
               OR EXISTS (SELECT 1 FROM messages m WHERE m.file_id = :fileId)
           """, nativeQuery = true)
    boolean isAttachedToContent(@Param("fileId") Long fileId);
}