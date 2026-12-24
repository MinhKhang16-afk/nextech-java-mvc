package vn.nextech.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.nextech.repository.CustomerAccountRepository;

import java.time.LocalDate;
import java.time.Month;
import java.time.Year;
import java.time.ZoneId;

@Component
public class LoyaltyBirthdayScheduler {
    private static final Logger log = LoggerFactory.getLogger(LoyaltyBirthdayScheduler.class);
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final CustomerAccountRepository accounts;
    private final LoyaltyService loyalty;

    public LoyaltyBirthdayScheduler(CustomerAccountRepository accounts, LoyaltyService loyalty) {
        this.accounts = accounts;
        this.loyalty = loyalty;
    }

    @Scheduled(cron = "0 5 8 * * *", zone = "Asia/Ho_Chi_Minh")
    public void issueBirthdayVouchers() {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        boolean includeLeapDayBirthdays = today.getMonth() == Month.FEBRUARY
            && today.getDayOfMonth() == 28 && !Year.isLeap(today.getYear());

        var birthdayMembers = accounts.findBirthdayMembers(
            today.getMonthValue(), today.getDayOfMonth(), includeLeapDayBirthdays
        );

        int issued = 0;
        for (var member : birthdayMembers) {
            try {
                if (loyalty.issueBirthdayVoucherIfEligible(member.accountId(), member.birthDate())) {
                    issued++;
                }
            } catch (RuntimeException ex) {
                log.warn("Could not issue a NEXTECH birthday reward for one member.", ex);
            }
        }
        if (issued > 0) {
            log.info("Issued {} NEXTECH birthday reward voucher(s).", issued);
        }
    }
}
