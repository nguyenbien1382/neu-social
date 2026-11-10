package vn.neu.edu.social.file.dto;

public record FileResponse(Long id, String url, String originalName, String fileType, Long size) {}