package top.codeflux.resumeMate.persistence;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import top.codeflux.resumeMate.persistence.mybatis.MybatisPlusTemplate;
import top.codeflux.resumeMate.persistence.mybatis.RowMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class ResumeRagRepositoryTest {

    @Test
    @SuppressWarnings("unchecked")
    void loadsMostRecentlyUpdatedChunksFirstWhenIndexIsLimited() {
        MybatisPlusTemplate sql = mock(MybatisPlusTemplate.class);
        ResumeRagRepository repository = new ResumeRagRepository(sql);

        repository.findAll(8000);

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        verify(sql).query(sqlCaptor.capture(), any(RowMapper.class), eq(8000));
        assertThat(sqlCaptor.getValue()).contains("ORDER BY updated_at DESC");
    }
}
