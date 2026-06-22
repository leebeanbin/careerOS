package com.careeros.global.config;

import com.careeros.domain.collector.entity.JobSourceConfig;
import com.careeros.domain.collector.repository.JobSourceConfigRepository;
import com.careeros.domain.job.entity.JobSource;
import com.careeros.domain.taxonomy.entity.RoleTaxonomy;
import com.careeros.domain.taxonomy.entity.SkillTaxonomy;
import com.careeros.domain.taxonomy.repository.MongoRoleTaxonomyRepository;
import com.careeros.domain.taxonomy.repository.MongoSkillTaxonomyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements ApplicationRunner {

    private final MongoSkillTaxonomyRepository skillRepo;
    private final MongoRoleTaxonomyRepository roleRepo;
    private final JobSourceConfigRepository jobSourceConfigRepository;

    @Value("${app.collector.greenhouse.board-tokens:}")
    private String greenhouseBoardTokens;

    @Override
    public void run(ApplicationArguments args) {
        seedSkills();
        seedRoles();
        seedJobSourceConfigs();
    }

    private void seedJobSourceConfigs() {
        if (!jobSourceConfigRepository.findAll().isEmpty()) return;
        if (greenhouseBoardTokens == null || greenhouseBoardTokens.isBlank()) return;

        log.info("Seeding JobSourceConfigs from environment...");
        for (String entry : greenhouseBoardTokens.split(",")) {
            String[] parts = entry.trim().split(":");
            if (parts.length < 2) continue;
            String companyName = parts[0].trim();
            String token = parts[1].trim();
            jobSourceConfigRepository.save(
                    JobSourceConfig.of(JobSource.GREENHOUSE, companyName, token, null));
        }
        log.info("JobSourceConfigs seeded");
    }

    private void seedSkills() {
        if (skillRepo.count() > 0) return;
        log.info("Seeding skill taxonomy...");

        List<SkillTaxonomy> skills = List.of(
            // BACKEND_FRAMEWORK
            SkillTaxonomy.of("skill_spring_boot", "Spring Boot",
                List.of("springboot", "spring boot 3", "spring-boot"), "BACKEND_FRAMEWORK",
                List.of("skill_spring", "skill_java"), 0.82),
            SkillTaxonomy.of("skill_spring", "Spring Framework",
                List.of("spring", "spring framework"), "BACKEND_FRAMEWORK",
                List.of("skill_spring_boot", "skill_java"), 0.75),
            SkillTaxonomy.of("skill_django", "Django",
                List.of("django", "django rest framework", "drf"), "BACKEND_FRAMEWORK",
                List.of("skill_python"), 0.65),
            SkillTaxonomy.of("skill_express", "Express.js",
                List.of("express", "expressjs", "express.js"), "BACKEND_FRAMEWORK",
                List.of("skill_nodejs", "skill_javascript"), 0.60),
            SkillTaxonomy.of("skill_nestjs", "NestJS",
                List.of("nestjs", "nest.js", "nest"), "BACKEND_FRAMEWORK",
                List.of("skill_typescript", "skill_nodejs"), 0.58),
            // LANGUAGE
            SkillTaxonomy.of("skill_java", "Java",
                List.of("java", "java 17", "java 21", "openjdk"), "LANGUAGE",
                List.of("skill_spring_boot", "skill_kotlin"), 0.85),
            SkillTaxonomy.of("skill_kotlin", "Kotlin",
                List.of("kotlin", "kotlin jvm"), "LANGUAGE",
                List.of("skill_java", "skill_spring_boot"), 0.70),
            SkillTaxonomy.of("skill_python", "Python",
                List.of("python", "python3", "python 3"), "LANGUAGE",
                List.of("skill_django", "skill_fastapi"), 0.88),
            SkillTaxonomy.of("skill_javascript", "JavaScript",
                List.of("javascript", "js", "es6", "es2022"), "LANGUAGE",
                List.of("skill_typescript", "skill_nodejs"), 0.80),
            SkillTaxonomy.of("skill_typescript", "TypeScript",
                List.of("typescript", "ts"), "LANGUAGE",
                List.of("skill_javascript", "skill_nestjs"), 0.78),
            SkillTaxonomy.of("skill_go", "Go",
                List.of("go", "golang"), "LANGUAGE",
                List.of(), 0.65),
            // DATABASE
            SkillTaxonomy.of("skill_postgresql", "PostgreSQL",
                List.of("postgresql", "postgres", "psql"), "DATABASE",
                List.of("skill_sql"), 0.78),
            SkillTaxonomy.of("skill_mysql", "MySQL",
                List.of("mysql", "mariadb"), "DATABASE",
                List.of("skill_sql"), 0.72),
            SkillTaxonomy.of("skill_mongodb", "MongoDB",
                List.of("mongodb", "mongo", "mongoose"), "DATABASE",
                List.of(), 0.68),
            SkillTaxonomy.of("skill_redis", "Redis",
                List.of("redis", "redis cache"), "DATABASE",
                List.of(), 0.75),
            SkillTaxonomy.of("skill_sql", "SQL",
                List.of("sql", "rdbms"), "DATABASE",
                List.of("skill_postgresql", "skill_mysql"), 0.85),
            // INFRA
            SkillTaxonomy.of("skill_docker", "Docker",
                List.of("docker", "docker compose", "dockerfile"), "INFRA",
                List.of("skill_kubernetes"), 0.82),
            SkillTaxonomy.of("skill_kubernetes", "Kubernetes",
                List.of("kubernetes", "k8s", "kubectl"), "INFRA",
                List.of("skill_docker"), 0.72),
            SkillTaxonomy.of("skill_aws", "AWS",
                List.of("aws", "amazon web services", "ec2", "ecs", "eks", "s3", "rds"), "INFRA",
                List.of(), 0.80),
            SkillTaxonomy.of("skill_gcp", "GCP",
                List.of("gcp", "google cloud", "google cloud platform"), "INFRA",
                List.of(), 0.62),
            SkillTaxonomy.of("skill_terraform", "Terraform",
                List.of("terraform", "terraform cloud", "hcl"), "INFRA",
                List.of("skill_aws", "skill_gcp"), 0.68),
            SkillTaxonomy.of("skill_jenkins", "Jenkins",
                List.of("jenkins", "jenkins pipeline", "jenkins ci"), "INFRA",
                List.of("skill_docker"), 0.55),
            // DATA
            SkillTaxonomy.of("skill_spark", "Apache Spark",
                List.of("spark", "apache spark", "pyspark"), "DATA",
                List.of("skill_python"), 0.60),
            SkillTaxonomy.of("skill_airflow", "Apache Airflow",
                List.of("airflow", "apache airflow"), "DATA",
                List.of("skill_python"), 0.55),
            SkillTaxonomy.of("skill_kafka", "Kafka",
                List.of("kafka", "apache kafka"), "DATA",
                List.of("skill_java"), 0.62),
            // ML
            SkillTaxonomy.of("skill_pytorch", "PyTorch",
                List.of("pytorch", "torch"), "ML",
                List.of("skill_python"), 0.60),
            SkillTaxonomy.of("skill_tensorflow", "TensorFlow",
                List.of("tensorflow", "tf", "keras"), "ML",
                List.of("skill_python"), 0.58),
            // BACKEND_FRAMEWORK (continued)
            SkillTaxonomy.of("skill_fastapi", "FastAPI",
                List.of("fastapi", "fast api"), "BACKEND_FRAMEWORK",
                List.of("skill_python"), 0.62),
            SkillTaxonomy.of("skill_nodejs", "Node.js",
                List.of("node", "nodejs", "node.js"), "BACKEND_FRAMEWORK",
                List.of("skill_javascript", "skill_typescript"), 0.72),
            // FRONTEND
            SkillTaxonomy.of("skill_react", "React",
                List.of("react", "reactjs", "react.js"), "FRONTEND",
                List.of("skill_javascript", "skill_typescript"), 0.85),
            SkillTaxonomy.of("skill_vue", "Vue.js",
                List.of("vue", "vuejs", "vue.js", "vue 3"), "FRONTEND",
                List.of("skill_javascript"), 0.68),
            SkillTaxonomy.of("skill_nextjs", "Next.js",
                List.of("next.js", "nextjs", "next"), "FRONTEND",
                List.of("skill_react", "skill_typescript"), 0.72)
        );
        skillRepo.saveAll(skills);
        log.info("Seeded {} skill taxonomy entries", skills.size());
    }

    private void seedRoles() {
        if (roleRepo.count() > 0) return;
        log.info("Seeding role taxonomy...");

        List<RoleTaxonomy> roles = List.of(
            RoleTaxonomy.of("BACKEND_ENGINEER", "Backend Engineer",
                List.of("skill_java", "skill_spring_boot", "skill_sql"),
                List.of("skill_redis", "skill_docker", "skill_postgresql"),
                List.of("FULLSTACK_ENGINEER", "DEVOPS_ENGINEER")),
            RoleTaxonomy.of("FRONTEND_ENGINEER", "Frontend Engineer",
                List.of("skill_javascript", "skill_react"),
                List.of("skill_typescript", "skill_nextjs"),
                List.of("FULLSTACK_ENGINEER")),
            RoleTaxonomy.of("FULLSTACK_ENGINEER", "Fullstack Engineer",
                List.of("skill_javascript", "skill_react", "skill_postgresql"),
                List.of("skill_typescript", "skill_docker"),
                List.of("BACKEND_ENGINEER", "FRONTEND_ENGINEER")),
            RoleTaxonomy.of("MOBILE_ENGINEER", "Mobile Engineer",
                List.of("skill_kotlin"),
                List.of("skill_java"),
                List.of()),
            RoleTaxonomy.of("DATA_ENGINEER", "Data Engineer",
                List.of("skill_python", "skill_sql"),
                List.of("skill_spark", "skill_airflow"),
                List.of("ML_ENGINEER")),
            RoleTaxonomy.of("ML_ENGINEER", "ML Engineer",
                List.of("skill_python"),
                List.of("skill_pytorch", "skill_tensorflow"),
                List.of("DATA_ENGINEER")),
            RoleTaxonomy.of("DEVOPS_ENGINEER", "DevOps Engineer",
                List.of("skill_docker", "skill_kubernetes", "skill_aws"),
                List.of("skill_terraform", "skill_jenkins"),
                List.of("BACKEND_ENGINEER")),
            RoleTaxonomy.of("SECURITY_ENGINEER", "Security Engineer",
                List.of("skill_python", "skill_docker"),
                List.of("skill_aws", "skill_kubernetes"),
                List.of("DEVOPS_ENGINEER")),
            RoleTaxonomy.of("QA_ENGINEER", "QA Engineer",
                List.of("skill_java", "skill_python"),
                List.of("skill_docker"),
                List.of()),
            RoleTaxonomy.of("UNKNOWN", "Unknown",
                List.of(), List.of(), List.of())
        );
        roleRepo.saveAll(roles);
        log.info("Seeded {} role taxonomy entries", roles.size());
    }
}
