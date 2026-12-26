package ru.netology.vacancyparser.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import ru.netology.vacancyparser.model.VacancySkill;

import java.util.Collection;

public interface VacancySkillRepository extends JpaRepository<VacancySkill, Long> {

    @Modifying
    @Query("delete from VacancySkill s where s.vacancy.id in :vacancyIds")
    int deleteByVacancyIds(Collection<String> vacancyIds);
}
