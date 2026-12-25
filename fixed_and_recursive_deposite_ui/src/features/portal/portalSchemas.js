import { z } from 'zod'

const requiredText = z.string().trim().min(1, 'This field is required.')
const positiveAmount = z.coerce.number().positive('Enter an amount greater than zero.')
const positiveInteger = z.coerce.number().int('Enter a whole number.').positive('Enter a number greater than zero.')
const currency = requiredText.toUpperCase().regex(/^[A-Z]{3}$/, 'Use a three-letter currency code, such as INR.')
const date = z.iso.date('Enter a valid date.')

function validateRanges(values, context, minAmount, maxAmount) {
  if (values[maxAmount] < values[minAmount]) {
    context.addIssue({ code: 'custom', path: [maxAmount], message: 'Maximum amount must be at least the minimum.' })
  }
  if (values.maxTenureMonths < values.minTenureMonths) {
    context.addIssue({ code: 'custom', path: ['maxTenureMonths'], message: 'Maximum tenure must be at least the minimum.' })
  }
}

export const customerSchema = z.object({
  customerCode: requiredText,
  fullName: requiredText,
  email: z.string().trim().email('Enter a valid email address.'),
  mobileNumber: z.string().trim().regex(/^\d{10}$/, 'Enter exactly 10 digits.'),
  dateOfBirth: date.refine((value) => {
    const now = new Date()
    const today = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`
    return value < today
  }, 'Date of birth must be in the past.'),
})

export const productSchema = z.object({
  productCode: requiredText,
  productName: requiredText,
  productType: z.enum(['FD', 'RD']),
  minDepositAmount: positiveAmount,
  maxDepositAmount: positiveAmount,
  minTenureMonths: positiveInteger,
  maxTenureMonths: positiveInteger,
}).superRefine((values, context) => validateRanges(values, context, 'minDepositAmount', 'maxDepositAmount'))

export const rateSchema = z.object({
  productCode: requiredText,
  customerSegment: requiredText,
  currency,
  minTenureMonths: positiveInteger,
  maxTenureMonths: positiveInteger,
  minAmount: positiveAmount,
  maxAmount: positiveAmount,
  annualInterestRate: z.coerce.number().min(0, 'Interest rate cannot be negative.'),
  effectiveFrom: date,
  effectiveTo: z.union([date, z.literal(''), z.null()]).optional(),
}).superRefine((values, context) => {
  validateRanges(values, context, 'minAmount', 'maxAmount')
  if (values.effectiveTo && values.effectiveTo < values.effectiveFrom) {
    context.addIssue({ code: 'custom', path: ['effectiveTo'], message: 'End date cannot precede the start date.' })
  }
})

export const accountSchema = z.object({
  customerId: requiredText,
  productCode: requiredText,
  customerSegment: requiredText,
  currency,
  amount: positiveAmount,
  tenureMonths: positiveInteger,
  openingDate: date,
})

export const transactionSchema = z.object({
  accountId: positiveInteger,
  referenceCode: requiredText,
  type: z.enum(['FD_FUNDING', 'RD_INSTALLMENT']),
  amount: positiveAmount,
  installmentNumber: z.union([z.literal(''), positiveInteger]).optional(),
}).superRefine((values, context) => {
  if (values.type === 'RD_INSTALLMENT' && !values.installmentNumber) {
    context.addIssue({ code: 'custom', path: ['installmentNumber'], message: 'An installment number is required for RD.' })
  }
  if (values.type === 'FD_FUNDING' && values.installmentNumber) {
    context.addIssue({ code: 'custom', path: ['installmentNumber'], message: 'Leave this blank for FD funding.' })
  }
})
