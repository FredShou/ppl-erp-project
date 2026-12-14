package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.ppl.erp.common.BizException;
import com.ppl.erp.entity.ProcessVocabulary;
import com.ppl.erp.entity.ProcessVocabularyOption;
import com.ppl.erp.entity.ProcessVocabularyOption.Category;
import com.ppl.erp.mapper.ProcessVocabularyMapper;
import com.ppl.erp.mapper.ProcessVocabularyOptionMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProcessVocabularyOptionService {
    private final ProcessVocabularyOptionMapper optionMapper;
    private final ProcessVocabularyMapper vocabularyMapper;

    public List<ProcessVocabularyOption> list() {
        return optionMapper.selectList(Wrappers.<ProcessVocabularyOption>lambdaQuery()
                .orderByAsc(ProcessVocabularyOption::getId));
    }

    public void create(Form form) {
        ProcessVocabularyOption option = new ProcessVocabularyOption();
        option.setCategory(form.category());
        option.setDisabled(false);
        applyForm(option, form);
        try {
            optionMapper.insert(option);
        } catch (DuplicateKeyException ex) {
            throw new BizException("该类别已存在相同的枚举值");
        }
    }

    @Transactional
    public void update(long id, Form form) {
        ProcessVocabularyOption option = lockOption(id);
        if (option.getCategory() != form.category()) {
            throw new BizException("请选择该枚举所属的类别");
        }
        if (!option.getValue().equals(form.value())) {
            requireUnused(option);
        }
        applyForm(option, form);
        try {
            optionMapper.updateById(option);
        } catch (DuplicateKeyException ex) {
            throw new BizException("该类别已存在相同的枚举值");
        }
    }

    public void setDisabled(long id, boolean disabled) {
        int affectedRows = optionMapper.update(Wrappers.<ProcessVocabularyOption>lambdaUpdate()
                .eq(ProcessVocabularyOption::getId, id)
                .set(ProcessVocabularyOption::getDisabled, disabled));
        if (affectedRows == 0) {
            throw new BizException("该枚举值已不存在，请刷新列表");
        }
    }

    @Transactional
    public void delete(long id) {
        requireUnused(lockOption(id));
        optionMapper.deleteById(id);
    }

    public String resolve(Category category, String value, String existingValue) {
        if (value.equals(existingValue)) {
            return value;
        }
        ProcessVocabularyOption option = optionMapper.selectOne(Wrappers.<ProcessVocabularyOption>lambdaQuery()
                .eq(ProcessVocabularyOption::getCategory, category)
                .eq(ProcessVocabularyOption::getValue, value)
                .last("FOR SHARE"));
        if (option == null || option.getDisabled()) {
            throw new BizException("请选择已启用的" + category.getLabel());
        }
        return option.getValue();
    }

    private ProcessVocabularyOption lockOption(long id) {
        ProcessVocabularyOption option = optionMapper.selectOne(Wrappers.<ProcessVocabularyOption>lambdaQuery()
                .eq(ProcessVocabularyOption::getId, id)
                .last("FOR UPDATE"));
        if (option == null) {
            throw new BizException("该枚举值已不存在，请刷新列表");
        }
        return option;
    }

    private void requireUnused(ProcessVocabularyOption option) {
        SFunction<ProcessVocabulary, String> field = switch (option.getCategory()) {
            case MACHINE_TYPE -> ProcessVocabulary::getMachineType;
            case FABRIC_LEVEL -> ProcessVocabulary::getFabricLevel;
            case PROCESS_GRADE -> ProcessVocabulary::getProcessGrade;
        };
        if (vocabularyMapper.exists(Wrappers.<ProcessVocabulary>lambdaQuery().eq(field, option.getValue()))) {
            throw new BizException("该枚举值已被工序词库引用，可停用或先调整对应工序");
        }
    }

    private static void applyForm(ProcessVocabularyOption option, Form form) {
        if (form.value().length() > form.category().getMaxLength()) {
            throw new BizException(form.category().getLabel() + "最多 " + form.category().getMaxLength() + " 个字符");
        }
        option.setValue(form.value());
        option.setNote(form.note());
    }

    public record Form(@NotNull Category category, @NotBlank @Size(max = 120) String value,
                       @Size(max = 200) String note) {
        public Form {
            value = value == null ? null : value.strip();
            note = note == null ? "" : note.strip();
        }
    }
}
