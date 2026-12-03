/*
 * Copyright 2024 EPAM Systems, Inc
 *
 * See the NOTICE file distributed with this work for additional information
 * regarding copyright ownership. Licensed under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.  See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */
package com.epam.deltix.tbwg.webapp.services.charting.transformations;

import com.epam.deltix.dfp.Decimal64Utils;
import com.epam.deltix.tbwg.messages.BboPoint;
import com.epam.deltix.tbwg.messages.FeedStatusMessage;
import com.epam.deltix.tbwg.messages.Message;
import com.epam.deltix.tbwg.messages.SnapshotMessage;
import com.epam.deltix.tbwg.webapp.model.charting.line.BBOElementDef;
import com.epam.deltix.timebase.messages.InstrumentMessage;
import com.epam.deltix.timebase.messages.service.FeedStatus;

import java.util.Collections;

/**
 * The transformation aggregates bbo from l1 data and converts into dto.
 */
public class BboAggregationTransformation extends AbstractChartTransformation<BBOElementDef, InstrumentMessage> {

    private final PeriodicityFilter filter;
    private final long startTime;
    private final long endTime;
    private final BBOElementDef bbo = new BBOElementDef();

    private long bidPrice = Decimal64Utils.NULL;
    private long askPrice = Decimal64Utils.NULL;

    public BboAggregationTransformation(String symbol, long periodicity, long startTime, long endTime) {
        super(Collections.singletonList(BboPoint.class), Collections.singletonList(BBOElementDef.class));

        this.filter = new PeriodicityFilter(periodicity, true);
        this.startTime = startTime;
        this.endTime = endTime;
    }

    @Override
    protected void onMessage(Message message) {
        if (message instanceof FeedStatusMessage) {
            FeedStatusMessage feedStatus = (FeedStatusMessage) message;
            if (feedStatus.getStatus() == FeedStatus.NOT_AVAILABLE) {
                sendEmpty(feedStatus.getTimestamp());
            }
        } else if (message instanceof SnapshotMessage) {
            if (bidPrice != Decimal64Utils.NULL && askPrice != Decimal64Utils.NULL) {
                send(((SnapshotMessage) message).getTimestamp());
            }
        }

        sendMessage(message);
    }

    @Override
    protected void onNextPoint(InstrumentMessage point) {
        if (point instanceof BboPoint) {
            BboPoint bboPoint = (BboPoint) point;
            if (bboPoint.getTimeStampMs() < startTime) {
                return;
            }

            bidPrice = bboPoint.getBidPrice();
            askPrice = bboPoint.getAskPrice();

            if (bidPrice != Decimal64Utils.NULL && askPrice != Decimal64Utils.NULL) {
                if (filter.test(bboPoint)) {
                    send(bboPoint.getTimeStampMs());
                }
            }
        }
    }

    private void send(long timestamp) {
        bbo.setTime(timestamp);
        bbo.setBidPrice(Decimal64Utils.toFloatString(bidPrice));
        bbo.setAskPrice(Decimal64Utils.toFloatString(askPrice));

        sendMessage(bbo);
    }

    private void sendEmpty(long timestamp) {
        bbo.setTime(timestamp);
        bbo.setBidPrice(Decimal64Utils.toFloatString(Decimal64Utils.NaN));
        bbo.setAskPrice(Decimal64Utils.toFloatString(Decimal64Utils.NaN));

        sendMessage(bbo);
    }

}