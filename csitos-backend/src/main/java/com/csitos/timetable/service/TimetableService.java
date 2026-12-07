package com.csitos.timetable.service;

import com.csitos.classroom.entity.ClassSection;
import com.csitos.classroom.repository.ClassSectionRepository;
import com.csitos.classroom.repository.StudentClassAssignmentRepository;
import com.csitos.faculty.entity.Faculty;
import com.csitos.faculty.repository.FacultyRepository;
import com.csitos.student.repository.StudentRepository;
import com.csitos.subject.entity.Subject;
import com.csitos.subject.entity.SubjectType;
import com.csitos.subject.repository.SubjectRepository;
import com.csitos.timetable.dto.TimetableEntryRequest;
import com.csitos.timetable.dto.TimetableEntryResponse;
import com.csitos.timetable.entity.LabAllocation;
import com.csitos.timetable.entity.TimetableEntry;
import com.csitos.timetable.repository.TimetableEntryRepository;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TimetableService {

    private final TimetableEntryRepository timetableRepository;
    private final ClassSectionRepository classSectionRepository;
    private final FacultyRepository facultyRepository;
    private final SubjectRepository subjectRepository;
    private final StudentRepository studentRepository;
    private final StudentClassAssignmentRepository studentClassAssignmentRepository;

    public TimetableService(
            TimetableEntryRepository timetableRepository,
            ClassSectionRepository classSectionRepository,
            FacultyRepository facultyRepository,
            SubjectRepository subjectRepository,
            StudentRepository studentRepository,
            StudentClassAssignmentRepository studentClassAssignmentRepository
    ) {
        this.timetableRepository = timetableRepository;
        this.classSectionRepository = classSectionRepository;
        this.facultyRepository = facultyRepository;
        this.subjectRepository = subjectRepository;
        this.studentRepository = studentRepository;
        this.studentClassAssignmentRepository = studentClassAssignmentRepository;
    }

    @Transactional(readOnly = true)
    public List<TimetableEntryResponse> list(
            String academicYear,
            Integer semester,
            Long classSectionId,
            Long facultyId,
            DayOfWeek dayOfWeek,
            boolean labOnly
    ) {
        return timetableRepository.findAllByOrderByAcademicYearDescDayOfWeekAscStartTimeAsc().stream()
                .filter(e -> academicYear == null || academicYear.isBlank() || e.getAcademicYear().equalsIgnoreCase(academicYear.trim()))
                .filter(e -> semester == null || e.getSemester().equals(semester))
                .filter(e -> classSectionId == null || e.getClassSection().getId().equals(classSectionId))
                .filter(e -> facultyId == null || e.getFaculty().getId().equals(facultyId))
                .filter(e -> dayOfWeek == null || e.getDayOfWeek() == dayOfWeek)
                .filter(e -> !labOnly || e.getLabAllocation() != null)
                .map(TimetableEntryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public TimetableEntryResponse getById(Long id) {
        TimetableEntry entry = timetableRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Timetable entry not found"));
        return TimetableEntryResponse.from(entry);
    }

    @Transactional(readOnly = true)
    public List<TimetableEntryResponse> myFacultyTimetable(String email, String academicYear, boolean labOnly) {
        return timetableRepository
                .findByFaculty_User_EmailIgnoreCaseOrderByAcademicYearDescDayOfWeekAscStartTimeAsc(email)
                .stream()
                .filter(e -> academicYear == null || academicYear.isBlank() || e.getAcademicYear().equalsIgnoreCase(academicYear.trim()))
                .filter(e -> !labOnly || e.getLabAllocation() != null)
                .map(TimetableEntryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TimetableEntryResponse> myStudentTimetable(String email, String academicYear) {
        var studentOpt = studentRepository.findByUser_Email(email);
        if (studentOpt.isEmpty()) {
            return List.of();
        }
        var student = studentOpt.get();
        String year = (academicYear != null && !academicYear.isBlank()) ? academicYear.trim() : student.getAcademicYear();
        var assignmentOpt = studentClassAssignmentRepository.findByStudent_IdAndAcademicYearAndActiveTrue(student.getId(), year);
        if (assignmentOpt.isEmpty()) {
            return List.of();
        }
        Long classId = assignmentOpt.get().getClassSection().getId();
        Integer studentSemester = student.getSemester();
        return timetableRepository.findByClassSection_IdOrderByAcademicYearDescDayOfWeekAscStartTimeAsc(classId).stream()
                .filter(e -> e.getAcademicYear().equalsIgnoreCase(year))
                .filter(e -> studentSemester == null || e.getSemester().equals(studentSemester))
                .map(TimetableEntryResponse::from)
                .toList();
    }

    @Transactional
    public TimetableEntryResponse create(TimetableEntryRequest request) {
        TimetableEntry entry = new TimetableEntry();
        applyAndValidate(entry, request, null);
        TimetableEntry saved = timetableRepository.save(entry);
        return TimetableEntryResponse.from(timetableRepository.findWithDetailsById(saved.getId()).orElse(saved));
    }

    @Transactional
    public TimetableEntryResponse update(Long id, TimetableEntryRequest request) {
        TimetableEntry entry = timetableRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Timetable entry not found"));
        applyAndValidate(entry, request, id);
        TimetableEntry saved = timetableRepository.save(entry);
        return TimetableEntryResponse.from(timetableRepository.findWithDetailsById(saved.getId()).orElse(saved));
    }

    @Transactional
    public void delete(Long id) {
        TimetableEntry entry = timetableRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Timetable entry not found"));
        timetableRepository.delete(entry);
    }

    private void applyAndValidate(TimetableEntry entry, TimetableEntryRequest request, Long excludeId) {
        if (!request.endTime().isAfter(request.startTime())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End time must be after start time");
        }

        String academicYear = request.academicYear().trim();
        String room = request.room().trim();
        String className = request.className().trim();
        String subjectName = request.subjectName().trim();
        String batchName = request.batchName() == null ? null : request.batchName().trim();
        if (batchName != null && batchName.isEmpty()) {
            batchName = null;
        }

        Faculty faculty = facultyRepository.findById(request.facultyId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Faculty profile not found"));

        boolean isLab = Boolean.TRUE.equals(request.labAllocated());
        if (isLab && batchName == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Batch name is required for lab allocations");
        }

        ClassSection classSection = resolveOrCreateClassSection(className, request.semester(), academicYear);
        Subject subject = resolveOrCreateSubject(subjectName, request.semester(), isLab);

        checkConflicts(academicYear, request, classSection.getId(), room, batchName, excludeId);

        entry.setAcademicYear(academicYear);
        entry.setSemester(request.semester());
        entry.setDayOfWeek(request.dayOfWeek());
        entry.setStartTime(request.startTime());
        entry.setEndTime(request.endTime());
        entry.setRoom(room);
        entry.setBatchName(batchName);
        entry.setClassSection(classSection);
        entry.setFaculty(faculty);
        entry.setSubject(subject);

        if (isLab) {
            LabAllocation lab = entry.getLabAllocation();
            if (lab == null) {
                lab = new LabAllocation();
                lab.setTimetableEntry(entry);
                entry.setLabAllocation(lab);
            }
            lab.setBatchName(batchName);
        } else {
            entry.setLabAllocation(null);
        }
    }

    private ClassSection resolveOrCreateClassSection(String className, Integer semester, String academicYear) {
        var existingOpt = classSectionRepository.findByClassNameIgnoreCaseAndAcademicYear(className, academicYear);
        if (existingOpt.isPresent()) {
            ClassSection existing = existingOpt.get();
            if (!existing.isActive()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Class section " + existing.getClassName() + " is inactive");
            }
            if (!existing.getSemester().equals(semester)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Class " + existing.getClassName() + " (" + academicYear + ") belongs to Semester " + existing.getSemester()
                );
            }
            return existing;
        }
        ClassSection created = new ClassSection();
        created.setClassName(className);
        created.setSemester(semester);
        created.setAcademicYear(academicYear);
        created.setActive(true);
        return classSectionRepository.save(created);
    }

    private Subject resolveOrCreateSubject(String subjectName, Integer semester, boolean isLab) {
        var existingOpt = subjectRepository.findAll().stream()
                .filter(s -> s.getSubjectName().equalsIgnoreCase(subjectName) && s.getSemester().equals(semester))
                .findFirst();
        if (existingOpt.isPresent()) {
            Subject existing = existingOpt.get();
            if (!existing.isActive()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Subject " + existing.getSubjectName() + " is inactive");
            }
            return existing;
        }
        Subject created = new Subject();
        created.setSubjectCode(generateUniqueSubjectCode(subjectName, semester));
        created.setSubjectName(subjectName);
        created.setSubjectType(isLab ? SubjectType.PRACTICAL : SubjectType.THEORY);
        created.setSemester(semester);
        created.setCredits(BigDecimal.valueOf(isLab ? 2.0 : 4.0));
        created.setActive(true);
        return subjectRepository.save(created);
    }

    private String generateUniqueSubjectCode(String subjectName, Integer semester) {
        String clean = subjectName.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
        if (clean.isEmpty()) {
            clean = "SUB";
        }
        String base = clean.substring(0, Math.min(clean.length(), 10)) + "-S" + semester;
        var existingCodes = subjectRepository.findAll().stream()
                .map(s -> s.getSubjectCode().toUpperCase(Locale.ROOT))
                .collect(java.util.stream.Collectors.toSet());
        String candidate = base;
        int suffix = 1;
        while (existingCodes.contains(candidate)) {
            candidate = base.substring(0, Math.min(base.length(), 24)) + "-" + suffix++;
        }
        return candidate;
    }

    private void checkConflicts(
            String academicYear,
            TimetableEntryRequest request,
            Long classSectionId,
            String room,
            String batchName,
            Long excludeId
    ) {
        List<TimetableEntry> overlapping = timetableRepository.findOverlappingEntries(
                academicYear,
                request.dayOfWeek(),
                request.startTime(),
                request.endTime(),
                excludeId
        );

        for (TimetableEntry existing : overlapping) {
            if (existing.getFaculty().getId().equals(request.facultyId())) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Faculty conflict: " + existing.getFaculty().getUser().getFullName()
                                + " is already scheduled in " + existing.getRoom()
                                + " (" + existing.getStartTime() + " - " + existing.getEndTime() + ")"
                );
            }
            if (existing.getRoom().equalsIgnoreCase(room)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Room/Lab conflict: " + existing.getRoom()
                                + " is already booked for " + existing.getClassSection().getClassName()
                                + " (" + existing.getStartTime() + " - " + existing.getEndTime() + ")"
                );
            }
            if (existing.getClassSection().getId().equals(classSectionId)) {
                String existingBatch = existing.getBatchName();
                boolean sameBatchOrWholeClass = existingBatch == null
                        || batchName == null
                        || existingBatch.equalsIgnoreCase(batchName);
                if (sameBatchOrWholeClass) {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Class schedule conflict: " + existing.getClassSection().getClassName()
                                    + (existingBatch != null ? " (" + existingBatch + ")" : "")
                                    + " already has " + existing.getSubject().getSubjectCode()
                                    + " (" + existing.getStartTime() + " - " + existing.getEndTime() + ")"
                    );
                }
            }
        }
    }
}
