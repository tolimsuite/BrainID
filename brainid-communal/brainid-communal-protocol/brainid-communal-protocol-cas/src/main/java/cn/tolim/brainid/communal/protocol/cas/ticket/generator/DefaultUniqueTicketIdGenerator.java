package cn.tolim.brainid.communal.protocol.cas.ticket.generator;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DefaultUniqueTicketIdGenerator implements UniqueTicketIdGenerator {

    protected final transient Logger logger = LoggerFactory.getLogger(this.getClass());

    private NumericGenerator numericGenerator;

    private TicketRandomStringGenerator randomStringGenerator;

    private String suffix;

    public DefaultUniqueTicketIdGenerator() {
        this(DefaultTicketRandomStringGenerator.DEFAULT_MAX_RANDOM_LENGTH);
    }

    public DefaultUniqueTicketIdGenerator(final int maxLength) {
        this(maxLength, null);
    }

    public DefaultUniqueTicketIdGenerator(final int maxLength, final String suffix) {
        setMaxLength(maxLength);
        setSuffix(suffix);
    }

    public DefaultUniqueTicketIdGenerator(final NumericGenerator numericGenerator,
                                          final TicketRandomStringGenerator randomStringGenerator,
                                          final String suffix) {
        this.randomStringGenerator = randomStringGenerator;
        this.numericGenerator = numericGenerator;
        setSuffix(suffix);
    }

    @Override
    public String getNewTicketId(final String prefix) {
        final String number = this.numericGenerator.getNextNumberAsString();
        final StringBuilder buffer = new StringBuilder(prefix.length() + 2
                + (StringUtils.isNotBlank(this.suffix) ? this.suffix.length() : 0) + this.randomStringGenerator.getMaxLength()
                + number.length());

        buffer.append(prefix);
        buffer.append('-');
        buffer.append(number);
        buffer.append('-');
        buffer.append(this.randomStringGenerator.getNewString());

        if (this.suffix != null) {
            buffer.append(this.suffix);
        }

        return buffer.toString();
    }

    public void setSuffix(final String suffix) {
        this.suffix = StringUtils.isNoneBlank(suffix) ? '-' + suffix : null;
    }

    public void setMaxLength(final int maxLength) {
        this.randomStringGenerator = new DefaultTicketRandomStringGenerator(maxLength);
        this.numericGenerator = new DefaultLongNumericGenerator(1);
    }

}
