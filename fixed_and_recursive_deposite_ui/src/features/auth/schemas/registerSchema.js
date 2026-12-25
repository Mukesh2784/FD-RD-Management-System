import { z } from 'zod'
import { passwordSchema } from './resetPasswordSchema'

export const registrationRoles = [
  { value: 'CUSTOMER', label: 'Customer', description: 'View customer records, deposit accounts, products, and applicable rates.' },
  { value: 'ADMIN', label: 'Admin', description: 'Request the backend Admin role; permissions are enforced by each service.' },
  { value: 'DEPOSIT_STAFF', label: 'Deposit Staff', description: 'Request the backend Deposit Staff role; permissions are enforced by each service.' },
  { value: 'DEPOSIT_CHECKER', label: 'Deposit Checker', description: 'Request the backend Deposit Checker role; permissions are enforced by each service.' },
  { value: 'PRODUCT_ADMINISTRATOR', label: 'Product Administrator', description: 'Manage customers, products, accounts, transactions, and maturity calculations.' },
  { value: 'RATE_ADMIN', label: 'Rate Admin', description: 'Request the backend Rate Admin role; permissions are enforced by each service.' },
  { value: 'RATE_MAKER', label: 'Rate Maker', description: 'Create rate drafts and submit your drafts for approval.' },
  { value: 'RATE_CHECKER', label: 'Rate Checker', description: 'Review, approve, or reject another maker\'s submitted rates.' },
  { value: 'AUDITOR', label: 'Auditor', description: 'Read customer records, deposit accounts, products, and rate versions.' },
]

export const registerSchema = z.object({
  fullName: z.string().trim().min(1, 'Full name is required'),
  email: z.string().trim().min(1, 'Email is required').email('Enter a valid email address'),
  password: passwordSchema,
  confirmPassword: z.string().min(1, 'Please confirm your password'),
  roles: z.array(z.enum(registrationRoles.map((role) => role.value), { error: 'Select a valid role.' }))
    .min(1, 'Select at least one role.')
    .default(['CUSTOMER']),
}).refine((values) => values.password === values.confirmPassword, {
  path: ['confirmPassword'],
  message: 'Passwords must match',
})
