package com.company.autoplatform.config;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.company.autoplatform.IntegrationTestSupport;
import com.company.autoplatform.workspace.WorkspaceEntity;
import com.company.autoplatform.workspace.WorkspaceMapper;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Import(TransactionalPolicyTests.RollbackProbeConfig.class)
class TransactionalPolicyTests extends IntegrationTestSupport {

    private static final String BASE_PACKAGE = "com.company.autoplatform";

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private RollbackProbe rollbackProbe;

    @Autowired
    private WorkspaceMapper workspaceMapper;

    @Test
    void everyTransactionalServiceMethodDeclaresRollbackForException() {
        for (String beanName : applicationContext.getBeanDefinitionNames()) {
            Class<?> beanType;
            try {
                beanType = applicationContext.getType(beanName);
            } catch (RuntimeException ignored) {
                continue;
            }
            if (beanType == null || !beanType.getName().startsWith(BASE_PACKAGE)) {
                continue;
            }
            Object bean = applicationContext.getBean(beanName);
            Class<?> targetClass = AopUtils.getTargetClass(bean);
            for (Method method : targetClass.getDeclaredMethods()) {
                Transactional annotation = AnnotatedElementUtils.findMergedAnnotation(method, Transactional.class);
                if (annotation == null) {
                    continue;
                }
                assertThat(Arrays.asList(annotation.rollbackFor()))
                        .as("%s#%s must declare rollbackFor = Exception.class", targetClass.getSimpleName(), method.getName())
                        .contains(Exception.class);
            }
        }
    }

    @Test
    void checkedExceptionInsideTransactionalMethodRollsBackTheWrite() {
        String workspaceCode = "rollback-probe-" + UUID.randomUUID().toString().replace("-", "");

        assertThatThrownBy(() -> rollbackProbe.insertWorkspaceThenFail(workspaceCode))
                .isInstanceOf(IOException.class)
                .hasMessageContaining("simulated checked failure");

        long remaining = workspaceMapper.selectCount(Wrappers.<WorkspaceEntity>lambdaQuery()
                .eq(WorkspaceEntity::getWorkspaceCode, workspaceCode));
        assertThat(remaining).isZero();
    }

    @Test
    void runtimeExceptionInsideTransactionalMethodRollsBackTheWrite() {
        String workspaceCode = "rollback-probe-runtime-" + UUID.randomUUID().toString().replace("-", "");

        assertThatThrownBy(() -> rollbackProbe.insertWorkspaceThenFailUnchecked(workspaceCode))
                .isInstanceOf(IllegalStateException.class);

        long remaining = workspaceMapper.selectCount(Wrappers.<WorkspaceEntity>lambdaQuery()
                .eq(WorkspaceEntity::getWorkspaceCode, workspaceCode));
        assertThat(remaining).isZero();
    }

    @TestConfiguration
    static class RollbackProbeConfig {
        @Bean
        RollbackProbe rollbackProbe(WorkspaceMapper workspaceMapper) {
            return new RollbackProbe(workspaceMapper);
        }
    }

    static class RollbackProbe {

        private final WorkspaceMapper workspaceMapper;

        RollbackProbe(WorkspaceMapper workspaceMapper) {
            this.workspaceMapper = workspaceMapper;
        }

        @Transactional(rollbackFor = Exception.class)
        public void insertWorkspaceThenFail(String workspaceCode) throws IOException {
            insertWorkspace(workspaceCode);
            throw new IOException("simulated checked failure");
        }

        @Transactional(rollbackFor = Exception.class)
        public void insertWorkspaceThenFailUnchecked(String workspaceCode) {
            insertWorkspace(workspaceCode);
            throw new IllegalStateException("simulated runtime failure");
        }

        private void insertWorkspace(String workspaceCode) {
            WorkspaceEntity entity = new WorkspaceEntity();
            entity.setWorkspaceCode(workspaceCode);
            entity.setWorkspaceName("Rollback Probe");
            entity.setWorkspaceType("PROJECT");
            entity.setInitializationMode("BLANK");
            entity.setStatus(1);
            entity.setCreatedAt(LocalDateTime.now());
            entity.setUpdatedAt(LocalDateTime.now());
            workspaceMapper.insert(entity);
        }
    }
}
