package cn.itbeien.power.rental.domain.model;

import cn.itbeien.power.common.api.BizException;
import cn.itbeien.power.common.api.ErrorCode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * 租借计费规则聚合根（纯 DDD 领域模型，零框架注解）
 * 支持分钟制/半小时制/小时制、免费宽限崖壁、多阶梯日封顶、总封顶时长直触发买宝及 VIP 免费时长抵扣
 *
 * @author 贝恩聊架构
 */
public record BillingRule(
        Long id,
        String tenantCode,
        String listId,
        String ruleName,
        PowerBankType powerBankType,
        BillType billType,
        int minutes,
        int freeMinutes,
        BigDecimal unitPrice,
        int topTime,
        BigDecimal dailyCapValue,
        int maxDuration,
        BigDecimal buyoutAmount,
        List<DailyCapStage> dailyCapStages,
        boolean defaultRule,
        String status,
        String createUser,
        LocalDateTime createdAt
) {

    public BillingRule {
        dailyCapStages = dailyCapStages == null
                ? List.of()
                : dailyCapStages.stream()
                .sorted(Comparator.comparing(DailyCapStage::maxDurationHours))
                .toList();
    }

    public static int resolveMinutes(BillType billType, Integer customMinutes) {
        if (billType == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "计费单位不能为空");
        }
        return switch (billType) {
            case HOUR -> 60;
            case HALF_HOUR -> 30;
            case MIN -> {
                if (customMinutes == null || customMinutes < 1 || customMinutes > 9999) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "分钟制计费周期必须在 1~9999 分钟之间");
                }
                yield customMinutes;
            }
        };
    }

    public static BigDecimal computeDailyCapValue(BillType billType, int minutes, BigDecimal unitPrice, int topTime) {
        if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "单位计费金额必须大于 0");
        }
        if (topTime < 1 || topTime > 24) {
            throw new BizException(ErrorCode.BAD_REQUEST, "日封顶时长必须在 1~24 小时之间");
        }
        return switch (billType) {
            case HOUR -> unitPrice.multiply(BigDecimal.valueOf(topTime)).setScale(2, RoundingMode.HALF_UP);
            case HALF_HOUR -> unitPrice.multiply(BigDecimal.valueOf(2L * topTime)).setScale(2, RoundingMode.HALF_UP);
            case MIN -> unitPrice.divide(BigDecimal.valueOf(minutes), 2, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(60L * topTime))
                    .setScale(2, RoundingMode.HALF_UP);
        };
    }

    public static void validate(
            BillType billType,
            int minutes,
            int freeMinutes,
            BigDecimal unitPrice,
            int topTime,
            int maxDuration,
            BigDecimal buyoutAmount,
            List<DailyCapStage> stages
    ) {
        resolveMinutes(billType, minutes);
        if (freeMinutes < 0 || freeMinutes > 60) {
            throw new BizException(ErrorCode.BAD_REQUEST, "免费时长必须在 0~60 分钟之间");
        }
        if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "单位计费金额必须大于 0");
        }
        if (topTime < 1 || topTime > 24) {
            throw new BizException(ErrorCode.BAD_REQUEST, "日封顶时长必须在 1~24 小时之间");
        }
        if (maxDuration < 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "总封顶时长不能小于 0");
        }
        if (buyoutAmount == null || buyoutAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "总封顶金额不能小于 0");
        }
        if (stages != null && !stages.isEmpty()) {
            BigDecimal prevHours = null;
            BigDecimal sumHours = BigDecimal.ZERO;
            BigDecimal sumCaps = BigDecimal.ZERO;
            for (DailyCapStage stage : stages) {
                if (stage == null || stage.maxDurationHours() == null || stage.capValue() == null) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "分段日封顶配置项不能为空");
                }
                if (stage.maxDurationHours().compareTo(BigDecimal.ZERO) <= 0) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "分段日封顶时长必须大于 0");
                }
                if (stage.capValue().compareTo(BigDecimal.ZERO) < 0) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "分段日封顶金额不能小于 0");
                }
                if (prevHours != null && stage.maxDurationHours().compareTo(prevHours) <= 0) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "分段日封顶时长必须严格递增");
                }
                prevHours = stage.maxDurationHours();
                sumHours = sumHours.add(stage.maxDurationHours());
                sumCaps = sumCaps.add(stage.capValue());
            }
            if (maxDuration > 0 && sumHours.compareTo(BigDecimal.valueOf(maxDuration)) > 0) {
                throw new BizException(ErrorCode.BAD_REQUEST, "日封顶时长总和不能大于总封顶时长");
            }
            if (sumCaps.compareTo(buyoutAmount) > 0) {
                throw new BizException(ErrorCode.BAD_REQUEST, "日封顶金额总和不能大于总封顶金额");
            }
        }
    }

    /**
     * 精确秒级分段计费引擎（支持暂停时长与 VIP/免单卡抵扣）
     */
    public FeeCalculationResult calculateFee(long durationSeconds, long pauseSeconds, long vipFreeSeconds) {
        BigDecimal orderAmount = baseCalculate(durationSeconds, pauseSeconds);
        BigDecimal discount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        if (vipFreeSeconds == -1L) {
            if (buyoutAmount == null || orderAmount.compareTo(buyoutAmount) < 0) {
                discount = orderAmount;
            }
        } else if (vipFreeSeconds > 0L) {
            BigDecimal realFee = baseCalculate(Math.max(0L, durationSeconds - vipFreeSeconds), pauseSeconds);
            discount = orderAmount.subtract(realFee).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal payAmount = orderAmount.subtract(discount).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        return new FeeCalculationResult(orderAmount, discount, payAmount);
    }

    /**
     * 快捷秒级计费（无暂停、无 VIP 优惠），返回应付金额
     */
    public BigDecimal calculateFee(long durationSeconds) {
        return calculateFee(durationSeconds, 0L, 0L).payAmount();
    }

    private BigDecimal baseCalculate(long durationSeconds, long pauseSeconds) {
        if (durationSeconds <= 0L) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        long effectivePause = Math.max(0L, pauseSeconds);
        long chargeableSeconds = Math.max(0L, durationSeconds - effectivePause);
        long freeSeconds = Math.max(0, freeMinutes) * 60L;
        if (chargeableSeconds <= freeSeconds) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        List<DailyCapStage> stages = dailyCapStages.isEmpty()
                ? List.of(new DailyCapStage(BigDecimal.valueOf(24), dailyCapValue))
                : dailyCapStages;

        long unitSec = Math.max(1, minutes) * 60L;
        BigDecimal total = BigDecimal.ZERO;
        long prevStageEndSec = 0L;
        BigDecimal prevCap = BigDecimal.ZERO;
        boolean matchedStage = false;

        for (DailyCapStage stage : stages) {
            long stageEndSec = stage.maxDurationHours().multiply(BigDecimal.valueOf(3600L)).longValue();
            if (chargeableSeconds < stageEndSec) {
                long stageSec = chargeableSeconds - prevStageEndSec;
                long units = stageSec > 0 ? (stageSec + unitSec - 1) / unitSec : 0L;
                BigDecimal candidate = prevCap.add(unitPrice.multiply(BigDecimal.valueOf(units)));
                total = candidate.min(stage.capValue());
                matchedStage = true;
                break;
            } else if (chargeableSeconds == stageEndSec) {
                long unitsWhole = (chargeableSeconds + unitSec - 1) / unitSec;
                BigDecimal candidate = unitPrice.multiply(BigDecimal.valueOf(unitsWhole));
                total = candidate.min(stage.capValue());
                matchedStage = true;
                break;
            } else {
                prevCap = stage.capValue();
                total = prevCap;
                prevStageEndSec = stageEndSec;
            }
        }

        if (!matchedStage && chargeableSeconds > prevStageEndSec) {
            long rem = chargeableSeconds - prevStageEndSec;
            long remUnits = (rem + unitSec - 1) / unitSec;
            total = total.add(unitPrice.multiply(BigDecimal.valueOf(remUnits)));
        }

        if (maxDuration > 0 && chargeableSeconds >= maxDuration * 3600L) {
            total = buyoutAmount;
        }
        if (buyoutAmount != null && buyoutAmount.compareTo(BigDecimal.ZERO) > 0 && total.compareTo(buyoutAmount) > 0) {
            total = buyoutAmount;
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    public BillingRule withDefaultRule(boolean newDefaultRule) {
        return new BillingRule(
                id, tenantCode, listId, ruleName, powerBankType, billType, minutes,
                freeMinutes, unitPrice, topTime, dailyCapValue, maxDuration, buyoutAmount,
                dailyCapStages, newDefaultRule, status, createUser, createdAt
        );
    }

    public BillingRule withStatus(String newStatus) {
        return new BillingRule(
                id, tenantCode, listId, ruleName, powerBankType, billType, minutes,
                freeMinutes, unitPrice, topTime, dailyCapValue, maxDuration, buyoutAmount,
                dailyCapStages, defaultRule, newStatus, createUser, createdAt
        );
    }

    public String summaryText() {
        String unitText = switch (billType) {
            case HOUR -> "小时";
            case HALF_HOUR -> "30分钟";
            case MIN -> minutes + "分钟";
        };
        return String.format(
                "前%d分钟免费，%.2f元/%s，日封顶%.2f元，总封顶%dh/%.2f元",
                freeMinutes, unitPrice, unitText, dailyCapValue, maxDuration, buyoutAmount
        );
    }
}
