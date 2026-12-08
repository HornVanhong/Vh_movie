package com.moviewebsite.api.catalogue.controller;

import com.moviewebsite.api.auth.security.AuthenticatedUser;
import com.moviewebsite.api.catalogue.domain.CatalogueMovieStatus;
import com.moviewebsite.api.catalogue.domain.ImageKind;
import com.moviewebsite.api.catalogue.dto.AdminMovieDto;
import com.moviewebsite.api.catalogue.dto.AdminMovieListItemDto;
import com.moviewebsite.api.catalogue.dto.CatalogueMovieCreateRequest;
import com.moviewebsite.api.catalogue.dto.CatalogueMovieUpdateRequest;
import com.moviewebsite.api.catalogue.dto.DeleteCatalogueMovieRequest;
import com.moviewebsite.api.catalogue.dto.UpdateCatalogueMovieStatusRequest;
import com.moviewebsite.api.catalogue.service.CatalogueAdminService;
import com.moviewebsite.api.catalogue.service.CatalogueIds;
import com.moviewebsite.api.catalogue.service.CatalogueImageUploader;
import com.moviewebsite.api.common.dto.PagedResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Admin catalogue management (FR-030–FR-036). Path IDs are strings parsed by hand so a malformed ID
 * gives the same 404 as an unknown one (SPEC-007 §2.3).
 */
@RestController
@RequestMapping("/api/v1/admin/movies")
@PreAuthorize("hasRole('ADMIN')")
public class AdminMovieController {

    private final CatalogueAdminService service;
    private final CatalogueImageUploader uploader;

    public AdminMovieController(CatalogueAdminService service, CatalogueImageUploader uploader) {
        this.service = service;
        this.uploader = uploader;
    }

    @GetMapping
    public ResponseEntity<PagedResponse<AdminMovieListItemDto>> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) CatalogueMovieStatus status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(service.list(q, status, page, size));
    }

    @PostMapping
    public ResponseEntity<AdminMovieDto> create(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody CatalogueMovieCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(principal.userId(), request));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AdminMovieDto> get(@PathVariable String id) {
        return ResponseEntity.ok(service.get(CatalogueIds.parseMovieId(id)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<AdminMovieDto> update(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String id,
            @Valid @RequestBody CatalogueMovieUpdateRequest request) {
        return ResponseEntity.ok(service.update(principal.userId(), CatalogueIds.parseMovieId(id), request));
    }

    @PutMapping(path = "/{id}/images/{kind}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AdminMovieDto> uploadImage(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String id,
            @PathVariable String kind,
            @RequestPart("file") MultipartFile file,
            @RequestParam(name = "rightsConfirmed", required = false) String rightsConfirmed,
            @RequestParam(name = "credit", required = false) String credit) throws IOException, NoResourceFoundException {
        ImageKind imageKind = kind(kind);
        return ResponseEntity.ok(uploader.upload(
                principal.userId(), CatalogueIds.parseMovieId(id), imageKind,
                file.getBytes(), file.getSize(), file.getContentType(), rightsConfirmed, credit));
    }

    @DeleteMapping("/{id}/images/{kind}")
    public ResponseEntity<AdminMovieDto> removeImage(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String id,
            @PathVariable String kind) throws NoResourceFoundException {
        ImageKind imageKind = kind(kind);
        return ResponseEntity.ok(service.removeImage(principal.userId(), CatalogueIds.parseMovieId(id), imageKind));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<AdminMovieDto> changeStatus(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String id,
            @Valid @RequestBody UpdateCatalogueMovieStatusRequest request) {
        return ResponseEntity.ok(service.changeStatus(principal.userId(), CatalogueIds.parseMovieId(id), request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String id,
            @Valid @RequestBody DeleteCatalogueMovieRequest request) {
        service.delete(principal.userId(), CatalogueIds.parseMovieId(id), request);
        return ResponseEntity.noContent().build();
    }

    /** Only {@code poster} and {@code backdrop} exist; anything else is an unknown resource. */
    private static ImageKind kind(String segment) throws NoResourceFoundException {
        return ImageKind.fromPath(segment)
                .orElseThrow(() -> new NoResourceFoundException(HttpMethod.PUT, "admin/movies/images"));
    }
}
