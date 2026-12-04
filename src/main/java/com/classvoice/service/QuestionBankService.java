package com.classvoice.service;

import com.classvoice.domain.QuestionBankItem;
import com.classvoice.domain.QuestionType;
import com.classvoice.repo.QuestionBankRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QuestionBankService {

    private final QuestionBankRepository repository;
    private final AuditService audit;

    public QuestionBankService(QuestionBankRepository repository, AuditService audit) {
        this.repository = repository;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<QuestionBankItem> all() {
        return repository.findAllByOrderByDisplayOrderAscIdAsc();
    }

    @Transactional(readOnly = true)
    public List<QuestionBankItem> allActive() {
        return repository.findAllByActiveTrueOrderByDisplayOrderAscIdAsc();
    }

    @Transactional(readOnly = true)
    public QuestionBankItem get(Long id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Question"));
    }

    @Transactional
    public QuestionBankItem create(Long actor, String category, String text, QuestionType type, String rawOptions,
                                   boolean required, boolean mandatory, int order) {
        String cat = category(category);
        QuestionRules.checkText(text);
        String options = QuestionRules.normalizeOptions(type, rawOptions);
        QuestionBankItem saved = repository.save(
                new QuestionBankItem(cat, text.trim(), type, options, required, mandatory, order));
        audit.log(actor, "QUESTION_CREATED", "QUESTION", String.valueOf(saved.getId()), "type=" + type);
        return saved;
    }

    @Transactional
    public void update(Long actor, Long id, String category, String text, QuestionType type, String rawOptions,
                       boolean required, boolean mandatory, int order) {
        QuestionBankItem q = get(id);
        String cat = category(category);
        QuestionRules.checkText(text);
        String options = QuestionRules.normalizeOptions(type, rawOptions);
        q.update(cat, text.trim(), type, options, required, mandatory, order);
        audit.log(actor, "QUESTION_UPDATED", "QUESTION", String.valueOf(id), "type=" + type);
    }

    @Transactional
    public void setActive(Long actor, Long id, boolean active) {
        QuestionBankItem q = get(id);
        q.setActive(active);
        audit.log(actor, "QUESTION_STATUS_CHANGED", "QUESTION", String.valueOf(id), "active=" + active);
    }

    private String category(String category) {
        String c = category == null ? "" : category.trim();
        if (c.length() < 2 || c.length() > 60) {
            throw new FieldValidationException("category", "Category must be 2 to 60 characters");
        }
        return c;
    }
}
