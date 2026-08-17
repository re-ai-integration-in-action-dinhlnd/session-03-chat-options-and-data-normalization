package com.example.booking.controller;

import com.example.booking.dto.ExtractionRequest;
import com.example.booking.entity.BookingEntity;
import com.example.booking.service.BookingETLService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controller exposing REST endpoints for raw text parsing, ETL execution, and database retrieval.
 */
@RestController
@RequestMapping("/api/v1/booking")
public class BookingETLController {

    private static final Logger log = LoggerFactory.getLogger(BookingETLController.class);

    private final BookingETLService bookingETLService;
    private final com.example.booking.repository.BookingRepository bookingRepository;

    public BookingETLController(BookingETLService bookingETLService,
                                com.example.booking.repository.BookingRepository bookingRepository) {
        this.bookingETLService = bookingETLService;
        this.bookingRepository = bookingRepository;
    }

    /**
     * Extracts structured booking data from unstructured text, validates defensively, and saves to Database.
     * 
     * @param request ExtractionRequest containing raw text
     * @return Saved BookingEntity
     */
    @PostMapping("/extract")
    public ResponseEntity<BookingEntity> extractBooking(@Valid @RequestBody ExtractionRequest request) {
        log.info("Received booking extraction request.");
        BookingEntity savedBooking = bookingETLService.extractAndSaveBooking(request.rawText());
        return ResponseEntity.status(HttpStatus.CREATED).body(savedBooking);
    }

    /**
     * Retrieves all saved bookings.
     */
    @GetMapping
    public ResponseEntity<List<BookingEntity>> getAllBookings() {
        return ResponseEntity.ok(bookingRepository.findAll());
    }
}
