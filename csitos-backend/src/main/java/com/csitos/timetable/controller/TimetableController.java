package com.csitos.timetable.controller;

import com.csitos.timetable.dto.TimetableEntryRequest;
import com.csitos.timetable.dto.TimetableEntryResponse;
import com.csitos.timetable.service.TimetableService;
import jakarta.validation.Valid;
import java.time.DayOfWeek;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/timetable")
public class TimetableController {

    private final TimetableService timetableService;

    public TimetableController(TimetableService timetableService) {
        this.timetableService = timetableService;
    }

    @GetMapping
    public List<TimetableEntryResponse> list(
            @RequestParam(required = false) String academicYear,
            @RequestParam(required = false) Integer semester,
            @RequestParam(required = false) Long classSectionId,
            @RequestParam(required = false) Long facultyId,
            @RequestParam(required = false) DayOfWeek dayOfWeek,
            @RequestParam(defaultValue = "false") boolean labOnly
    ) {
        return timetableService.list(academicYear, semester, classSectionId, facultyId, dayOfWeek, labOnly);
    }

    @GetMapping("/labs")
    public List<TimetableEntryResponse> listLabAllocations(
            @RequestParam(required = false) String academicYear,
            @RequestParam(required = false) Integer semester,
            @RequestParam(required = false) DayOfWeek dayOfWeek
    ) {
        return timetableService.list(academicYear, semester, null, null, dayOfWeek, true);
    }

    @GetMapping("/mine")
    public List<TimetableEntryResponse> myFacultyTimetable(
            Authentication authentication,
            @RequestParam(required = false) String academicYear,
            @RequestParam(defaultValue = "false") boolean labOnly
    ) {
        return timetableService.myFacultyTimetable(authentication.getName(), academicYear, labOnly);
    }

    @GetMapping("/students/me")
    public List<TimetableEntryResponse> myStudentTimetable(
            Authentication authentication,
            @RequestParam(required = false) String academicYear
    ) {
        return timetableService.myStudentTimetable(authentication.getName(), academicYear);
    }

    @GetMapping("/{id}")
    public TimetableEntryResponse getById(@PathVariable Long id) {
        return timetableService.getById(id);
    }

    @PostMapping
    public ResponseEntity<TimetableEntryResponse> create(@Valid @RequestBody TimetableEntryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(timetableService.create(request));
    }

    @PutMapping("/{id}")
    public TimetableEntryResponse update(@PathVariable Long id, @Valid @RequestBody TimetableEntryRequest request) {
        return timetableService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        timetableService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
