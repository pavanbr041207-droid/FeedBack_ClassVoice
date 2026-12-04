package com.classvoice.repo;

import com.classvoice.domain.QuestionBankItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuestionBankRepository extends JpaRepository<QuestionBankItem, Long> {
    List<QuestionBankItem> findAllByOrderByDisplayOrderAscIdAsc();

    List<QuestionBankItem> findAllByActiveTrueOrderByDisplayOrderAscIdAsc();
}
