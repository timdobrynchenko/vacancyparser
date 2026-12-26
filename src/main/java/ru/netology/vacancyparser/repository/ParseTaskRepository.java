package ru.netology.vacancyparser.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;
import ru.netology.vacancyparser.model.ParseStatus;
import ru.netology.vacancyparser.model.ParseTask;

import java.util.List;

public interface ParseTaskRepository extends JpaRepository<ParseTask, Long> {

    List<ParseTask> findTop50ByOrderByIdDesc();

    List<ParseTask> findTop50ByStatusOrderByIdDesc(ParseStatus status);

    long countByStatus(ParseStatus status);

    @Transactional
    @Modifying
    @Query("update ParseTask t set t.status = :status, t.worker = :worker where t.id = :id")
    int updateStatus(Long id, ParseStatus status, String worker);
}
