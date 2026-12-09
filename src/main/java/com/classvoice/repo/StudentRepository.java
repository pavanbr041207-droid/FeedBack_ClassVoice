package com.classvoice.repo;

import com.classvoice.domain.Student;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentRepository extends JpaRepository<Student, Long> {

    Optional<Student> findByUser_Id(Long userId);

    @Query("select s from Student s join fetch s.user u join fetch s.section sec join fetch sec.department d "
            + "join fetch sec.semester m join fetch m.academicYear y "
            + "where (lower(u.username) like :q or lower(s.fullName) like :q) "
            + "order by d.code asc, u.username asc")
    List<Student> searchAll(@Param("q") String q);

    @Query("select s from Student s join fetch s.user u join fetch s.section sec join fetch sec.department d "
            + "join fetch sec.semester m join fetch m.academicYear y "
            + "where d.id = :departmentId and (lower(u.username) like :q or lower(s.fullName) like :q) "
            + "order by d.code asc, u.username asc")
    List<Student> searchByDepartment(@Param("departmentId") Long departmentId, @Param("q") String q);

    @Query("select s from Student s join fetch s.user u join fetch s.section sec join fetch sec.department d "
            + "join fetch sec.semester m join fetch m.academicYear y where sec.id = :sectionId order by u.username asc")
    List<Student> findAllInSection(@Param("sectionId") Long sectionId);

    @Query("select s from Student s join fetch s.user u join fetch s.section sec join fetch sec.department d "
            + "join fetch sec.semester m join fetch m.academicYear y where m.id = :semesterId order by u.username asc")
    List<Student> findAllInSemester(@Param("semesterId") Long semesterId);

    @Query("select count(s) from Student s join s.user u where s.section.id = :sectionId and u.status = com.classvoice.domain.UserStatus.ACTIVE")
    long countActiveInSection(@Param("sectionId") Long sectionId);

    @Query("select s from Student s join fetch s.user u where s.section.id = :sectionId and u.status = com.classvoice.domain.UserStatus.ACTIVE")
    List<Student> findActiveInSection(@Param("sectionId") Long sectionId);

    @Query("select s from Student s join fetch s.user u where u.status = com.classvoice.domain.UserStatus.ACTIVE "
            + "and s.expectedGraduationDate is not null and s.expectedGraduationDate <= :today")
    List<Student> findGraduated(@Param("today") LocalDate today);

    @Query("select s from Student s join fetch s.user u join fetch s.section sec "
            + "where sec.semester.id = :semesterId and sec.department.id = :departmentId "
            + "and u.status = com.classvoice.domain.UserStatus.ACTIVE order by u.username asc")
    List<Student> findActiveInSemesterAndDepartment(@Param("semesterId") Long semesterId,
                                                    @Param("departmentId") Long departmentId);
}
