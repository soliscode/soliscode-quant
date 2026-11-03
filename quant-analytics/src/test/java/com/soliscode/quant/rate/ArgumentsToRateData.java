package com.soliscode.quant.rate;

import org.junit.jupiter.params.aggregator.AggregateWith;

import java.lang.annotation.*;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
@AggregateWith(RateDataAggregator.class)
public @interface ArgumentsToRateData {
}
