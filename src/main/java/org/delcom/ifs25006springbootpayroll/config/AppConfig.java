package org.delcom.ifs25006springbootpayroll.config;

import org.delcom.ifs25006springbootpayroll.adapter.ai.AiMetricsTracker;
import org.delcom.ifs25006springbootpayroll.adapter.ai.AiRateLimiter;
import org.delcom.ifs25006springbootpayroll.adapter.ai.AiResponseCache;
import org.delcom.ifs25006springbootpayroll.adapter.ai.OpenAiCompatibleGateway;
import org.delcom.ifs25006springbootpayroll.adapter.export.CsvExporter;
import org.delcom.ifs25006springbootpayroll.adapter.presenter.PayrollPresenter;
import org.delcom.ifs25006springbootpayroll.adapter.repository.JdbcAdjustmentRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.JdbcAiFeedbackRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.JdbcAttendanceRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.JdbcAuditRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.JdbcDepartmentRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.JdbcEmployeeRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.JdbcOpeningBalanceRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.JdbcPayrollRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.JdbcRuleRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.JdbcUserRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.RuleSeed;
import org.delcom.ifs25006springbootpayroll.adapter.repository.SchemaInitializer;
import org.delcom.ifs25006springbootpayroll.adapter.security.FieldCipher;
import org.delcom.ifs25006springbootpayroll.adapter.security.NoopFieldCipher;
import org.delcom.ifs25006springbootpayroll.adapter.security.TokenSigner;
import org.delcom.ifs25006springbootpayroll.adapter.storage.FileStorage;
import org.delcom.ifs25006springbootpayroll.domain.port.IAiGateway;
import org.delcom.ifs25006springbootpayroll.domain.port.IFieldCipher;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAdjustmentRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAiFeedbackRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAttendanceRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAuditRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IDepartmentRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IEmployeeRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IOpeningBalanceRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IPayrollRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IRuleRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;
import org.delcom.ifs25006springbootpayroll.usecase.AdjustmentUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.AiAdminUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.AiAssistantUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.AiSupport;
import org.delcom.ifs25006springbootpayroll.usecase.AttendanceUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.AuditUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.AuthUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.CopilotUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.DepartmentUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.DraftMessageUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.EmployeeUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.ExecutiveReportUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.ForecastUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.PayrollUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.PayslipDiffUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.PayslipUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.ReadinessAdvisorUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.ReportUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.RiskReviewUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.RuleUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.SampleDataUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.SmartImportUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.UserAdminUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import tools.jackson.databind.ObjectMapper;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.ZoneId;
import java.util.Base64;
import java.util.concurrent.TimeUnit;

/**
 * Composition root Spring yang menghubungkan seluruh port domain, adapter JDBC/keamanan, dan use case.
 */
@Configuration
public class AppConfig {

    private static final Logger log = LoggerFactory.getLogger(AppConfig.class);

    public record AppSettings(String companyName, boolean cookieSecure) {
    }

    @Bean
    public Clock clock() {
        return Clock.system(ZoneId.of("Asia/Jakarta"));
    }

    @Bean
    public AppSettings appSettings(
            @Value("${app.company-name:PT Nusantara Karya Sejahtera}") String companyName,
            @Value("${app.cookie-secure:false}") boolean cookieSecure
    ) {
        return new AppSettings(companyName, cookieSecure);
    }

    @Bean
    public IFieldCipher fieldCipher(
            @Value("${app.data-enc-key:}") String encKeyBase64,
            @Value("${app.require-encryption:false}") boolean requireEncryption
    ) {
        if (encKeyBase64 == null || encKeyBase64.isBlank()) {
            if (requireEncryption) {
                throw new IllegalStateException("DATA_ENC_KEY wajib diisi saat REQUIRE_ENCRYPTION=true.");
            }
            log.warn("DATA_ENC_KEY tidak diisi; menggunakan NoopFieldCipher (hanya untuk pengembangan).");
            return new NoopFieldCipher();
        }
        return new FieldCipher(Base64.getDecoder().decode(encKeyBase64.trim()));
    }

    @Bean
    public TokenSigner tokenSigner(@Value("${app.cookie-secret:}") String cookieSecret) {
        byte[] bytes = cookieSecret == null ? new byte[0] : cookieSecret.trim().getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            log.warn("APP_COOKIE_SECRET kosong atau < 32 byte; membuat secret acak per proses (hanya untuk pengembangan).");
            byte[] randomSecret = new byte[32];
            new SecureRandom().nextBytes(randomSecret);
            return new TokenSigner(randomSecret);
        }
        return new TokenSigner(bytes);
    }

    @Bean
    public SecurityHeadersFilter securityHeadersFilter() {
        return new SecurityHeadersFilter();
    }

    @Bean
    public IUserRepository userRepository(DataSource dataSource) {
        SchemaInitializer.initialize(dataSource);
        RuleSeed.seedIfEmpty(dataSource);
        return new JdbcUserRepository(dataSource);
    }

    @Bean
    public IDepartmentRepository departmentRepository(DataSource dataSource) {
        return new JdbcDepartmentRepository(dataSource);
    }

    @Bean
    public IEmployeeRepository employeeRepository(DataSource dataSource, IFieldCipher fieldCipher) {
        return new JdbcEmployeeRepository(dataSource, fieldCipher);
    }

    @Bean
    public IAttendanceRepository attendanceRepository(DataSource dataSource) {
        return new JdbcAttendanceRepository(dataSource);
    }

    @Bean
    public IAdjustmentRepository adjustmentRepository(DataSource dataSource) {
        return new JdbcAdjustmentRepository(dataSource);
    }

    @Bean
    public IPayrollRepository payrollRepository(DataSource dataSource, IFieldCipher fieldCipher) {
        return new JdbcPayrollRepository(dataSource, fieldCipher);
    }

    @Bean
    public IRuleRepository ruleRepository(DataSource dataSource) {
        return new JdbcRuleRepository(dataSource);
    }

    @Bean
    public IAuditRepository auditRepository(DataSource dataSource) {
        return new JdbcAuditRepository(dataSource);
    }

    @Bean
    public IOpeningBalanceRepository openingBalanceRepository(DataSource dataSource) {
        return new JdbcOpeningBalanceRepository(dataSource);
    }

    @Bean
    public IAiFeedbackRepository aiFeedbackRepository(DataSource dataSource) {
        return new JdbcAiFeedbackRepository(dataSource);
    }

    @Bean
    public PayrollPresenter payrollPresenter() {
        return new PayrollPresenter();
    }

    @Bean
    public CsvExporter csvExporter(
            @Value("${app.csv-delimiter:;}") String delimiter,
            PayrollPresenter presenter
    ) {
        return new CsvExporter(delimiter, presenter);
    }

    @Bean
    public FileStorage fileStorage(@Value("${app.upload-dir:uploads}") String uploadDir) {
        return new FileStorage(uploadDir);
    }

    @Bean
    public AuthUseCase authUseCase(IUserRepository userRepository, IAuditRepository auditRepository, Clock clock) {
        return new AuthUseCase(userRepository, auditRepository, clock);
    }

    @Bean
    public UserAdminUseCase userAdminUseCase(
            IUserRepository userRepository,
            IAuditRepository auditRepository,
            Clock clock
    ) {
        return new UserAdminUseCase(userRepository, auditRepository, clock);
    }

    @Bean
    public DepartmentUseCase departmentUseCase(
            IDepartmentRepository departmentRepository,
            IAuditRepository auditRepository,
            Clock clock
    ) {
        return new DepartmentUseCase(departmentRepository, auditRepository, clock);
    }

    @Bean
    public EmployeeUseCase employeeUseCase(
            IEmployeeRepository employeeRepository,
            IDepartmentRepository departmentRepository,
            IOpeningBalanceRepository openingBalanceRepository,
            IPayrollRepository payrollRepository,
            UserAdminUseCase userAdminUseCase,
            IAuditRepository auditRepository,
            Clock clock
    ) {
        return new EmployeeUseCase(
                employeeRepository, departmentRepository, openingBalanceRepository,
                payrollRepository, userAdminUseCase, auditRepository, clock
        );
    }

    @Bean
    public AttendanceUseCase attendanceUseCase(
            IAttendanceRepository attendanceRepository,
            IEmployeeRepository employeeRepository,
            IPayrollRepository payrollRepository,
            IAuditRepository auditRepository,
            Clock clock
    ) {
        return new AttendanceUseCase(
                attendanceRepository, employeeRepository, payrollRepository, auditRepository, clock
        );
    }

    @Bean
    public AdjustmentUseCase adjustmentUseCase(
            IAdjustmentRepository adjustmentRepository,
            IEmployeeRepository employeeRepository,
            IPayrollRepository payrollRepository,
            IRuleRepository ruleRepository,
            IAuditRepository auditRepository,
            Clock clock
    ) {
        return new AdjustmentUseCase(
                adjustmentRepository, employeeRepository, payrollRepository, ruleRepository, auditRepository, clock
        );
    }

    @Bean
    public PayrollUseCase payrollUseCase(
            IPayrollRepository payrollRepository,
            IEmployeeRepository employeeRepository,
            IDepartmentRepository departmentRepository,
            IAttendanceRepository attendanceRepository,
            IAdjustmentRepository adjustmentRepository,
            IOpeningBalanceRepository openingBalanceRepository,
            IRuleRepository ruleRepository,
            IAuditRepository auditRepository,
            Clock clock
    ) {
        return new PayrollUseCase(
                payrollRepository, employeeRepository, departmentRepository, attendanceRepository,
                adjustmentRepository, openingBalanceRepository, ruleRepository, auditRepository, clock
        );
    }

    @Bean
    public PayslipUseCase payslipUseCase(
            IPayrollRepository payrollRepository,
            IEmployeeRepository employeeRepository
    ) {
        return new PayslipUseCase(payrollRepository, employeeRepository);
    }

    @Bean
    public ReportUseCase reportUseCase(
            IPayrollRepository payrollRepository,
            IAuditRepository auditRepository,
            PayrollPresenter presenter,
            Clock clock
    ) {
        return new ReportUseCase(payrollRepository, auditRepository, presenter, clock);
    }

    @Bean
    public RuleUseCase ruleUseCase(
            IRuleRepository ruleRepository,
            IPayrollRepository payrollRepository,
            IAuditRepository auditRepository,
            Clock clock
    ) {
        return new RuleUseCase(ruleRepository, payrollRepository, auditRepository, clock);
    }

    @Bean
    public AuditUseCase auditUseCase(IAuditRepository auditRepository, Clock clock) {
        return new AuditUseCase(auditRepository, clock);
    }

    @Bean
    public AiResponseCache aiResponseCache(
            Clock clock,
            @Value("${app.ai.cache-ttl-seconds:600}") long ttlSeconds
    ) {
        return new AiResponseCache(clock, ttlSeconds);
    }

    @Bean
    public AiRateLimiter aiRateLimiter(
            Clock clock,
            @Value("${app.ai.rate-limit-per-hour:30}") int maxPerHour,
            @Value("${app.ai.features:copilot,risk,readiness,payslip,forecast,import,draft,report}") String features
    ) {
        return new AiRateLimiter(clock, maxPerHour, features);
    }

    @Bean
    public AiMetricsTracker aiMetricsTracker() {
        return new AiMetricsTracker();
    }

    @Bean
    public IAiGateway aiGateway(
            @Value("${app.ai.endpoint:}") String endpoint,
            @Value("${app.ai.api-key:}") String apiKey,
            @Value("${app.ai.model:}") String model,
            @Value("${app.ai.timeout-seconds:20}") int timeoutSeconds,
            @Value("${app.ai.enabled:true}") boolean enabled,
            @Value("${app.ai.stream:true}") boolean streamEnabled,
            @Value("${app.ai.max-tokens:900}") int maxTokens,
            Clock clock,
            ObjectMapper objectMapper
    ) {
        java.net.http.HttpClient client = java.net.http.HttpClient.newBuilder()
                .connectTimeout(java.time.Duration.ofSeconds(Math.max(1, timeoutSeconds)))
                .build();
        return new OpenAiCompatibleGateway(
                endpoint,
                apiKey,
                model,
                new OpenAiCompatibleGateway.GatewayOptions(timeoutSeconds, enabled, streamEnabled, maxTokens, 200L),
                client,
                objectMapper,
                clock
        );
    }

    @Bean
    public AiAssistantUseCase aiAssistantUseCase(
            IAiGateway aiGateway,
            IPayrollRepository payrollRepository,
            PayslipUseCase payslipUseCase,
            IAuditRepository auditRepository,
            PayrollPresenter presenter,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        return new AiAssistantUseCase(
                aiGateway, payrollRepository, payslipUseCase, auditRepository, presenter, objectMapper, clock
        );
    }

    @Bean
    public AiSupport aiSupport(
            IAiGateway aiGateway,
            AiRateLimiter aiRateLimiter,
            AiResponseCache aiResponseCache,
            AiMetricsTracker aiMetricsTracker,
            IEmployeeRepository employeeRepository,
            IAuditRepository auditRepository,
            Clock clock
    ) {
        return new AiSupport(aiGateway, aiRateLimiter, aiResponseCache, aiMetricsTracker, employeeRepository, auditRepository, clock);
    }

    @Bean
    public CopilotUseCase copilotUseCase(
            AiSupport aiSupport,
            IPayrollRepository payrollRepository,
            PayrollUseCase payrollUseCase,
            ReportUseCase reportUseCase,
            PayslipUseCase payslipUseCase,
            IAuditRepository auditRepository,
            PayrollPresenter presenter,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        return new CopilotUseCase(aiSupport, payrollRepository, payrollUseCase, reportUseCase, payslipUseCase, auditRepository, presenter, objectMapper, clock);
    }

    @Bean
    public RiskReviewUseCase riskReviewUseCase(AiSupport aiSupport, IPayrollRepository payrollRepository) {
        return new RiskReviewUseCase(aiSupport, payrollRepository);
    }

    @Bean
    public ReadinessAdvisorUseCase readinessAdvisorUseCase(AiSupport aiSupport, PayrollUseCase payrollUseCase) {
        return new ReadinessAdvisorUseCase(aiSupport, payrollUseCase);
    }

    @Bean
    public PayslipDiffUseCase payslipDiffUseCase(AiSupport aiSupport, PayslipUseCase payslipUseCase, PayrollPresenter presenter) {
        return new PayslipDiffUseCase(aiSupport, payslipUseCase, presenter);
    }

    @Bean
    public ForecastUseCase forecastUseCase(
            AiSupport aiSupport,
            IRuleRepository ruleRepository,
            IPayrollRepository payrollRepository,
            PayrollPresenter presenter,
            Clock clock
    ) {
        return new ForecastUseCase(aiSupport, ruleRepository, payrollRepository, presenter, clock);
    }

    @Bean
    public SmartImportUseCase smartImportUseCase(
            AiSupport aiSupport,
            IEmployeeRepository employeeRepository,
            ObjectMapper objectMapper
    ) {
        return new SmartImportUseCase(aiSupport, employeeRepository, objectMapper);
    }

    @Bean
    public SampleDataUseCase sampleDataUseCase(
            AiSupport aiSupport,
            DepartmentUseCase departmentUseCase,
            EmployeeUseCase employeeUseCase,
            AttendanceUseCase attendanceUseCase,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        return new SampleDataUseCase(aiSupport, departmentUseCase, employeeUseCase, attendanceUseCase, objectMapper, clock);
    }

    @Bean
    public DraftMessageUseCase draftMessageUseCase(AiSupport aiSupport, IPayrollRepository payrollRepository, PayrollPresenter presenter) {
        return new DraftMessageUseCase(aiSupport, payrollRepository, presenter);
    }

    @Bean
    public ExecutiveReportUseCase executiveReportUseCase(
            AiSupport aiSupport,
            IPayrollRepository payrollRepository,
            ReportUseCase reportUseCase,
            RiskReviewUseCase riskReviewUseCase,
            PayrollPresenter presenter
    ) {
        return new ExecutiveReportUseCase(aiSupport, payrollRepository, reportUseCase, riskReviewUseCase, presenter);
    }

    @Bean
    public AiAdminUseCase aiAdminUseCase(
            IAiGateway aiGateway,
            AiRateLimiter aiRateLimiter,
            AiMetricsTracker aiMetricsTracker,
            IAiFeedbackRepository feedbackRepository,
            IAuditRepository auditRepository,
            Clock clock
    ) {
        return new AiAdminUseCase(aiGateway, aiRateLimiter, aiMetricsTracker, feedbackRepository, auditRepository, clock);
    }

    @Bean
    public ApplicationRunner seedRootAdmin(
            AuthUseCase authUseCase,
            @Value("${app.root-username:admin}") String rootUsername,
            @Value("${app.root-password:admin}") String rootPassword
    ) {
        return args -> authUseCase.ensureRootAdmin(rootUsername, rootPassword);
    }

    @Bean
    public WebMvcConfigurer uploadsResourceConfigurer(FileStorage fileStorage) {
        return new WebMvcConfigurer() {
            @Override
            public void addResourceHandlers(ResourceHandlerRegistry registry) {
                String uri = fileStorage.getRootDir().toUri().toString();
                String location = uri.endsWith("/") ? uri : uri + "/";
                registry.addResourceHandler("/uploads/**")
                        .addResourceLocations(location)
                        .setCacheControl(CacheControl.maxAge(365, TimeUnit.DAYS).cachePublic().immutable());
            }
        };
    }
}
