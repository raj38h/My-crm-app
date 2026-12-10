import { dmyShort, type Visit } from './model.ts'

/** The morning WhatsApp "Today's Plan" message, same as the Android app. */
export function planText(date: string, visits: Visit[]): string {
  let out = `Today's Plan\nDate: ${dmyShort(date)}\n`
  visits.forEach((v, i) => {
    const no = String(i + 1).padStart(2, '0')
    out += '\n'
    out += `*${no}.Customer Name :*${v.companyName.trim()}\n`
    out += `Type of Customer : ${v.customerType}\n`
    out += `Type of Visit/Stage : ${v.visitStage.trim()}\n`
    out += `Meeting time : ${v.meetingTime.trim()}\n`
    out += `Contact Person Name : ${v.contactName.trim()}\n`
    out += `Designation : ${v.designation.trim()}\n`
    out += `Consultant/Project Name: ${v.consultant.trim()}\n`
  })
  return out.trimEnd()
}

/** The evening "Today's Report", same as the Android app. */
export function reportText(date: string, visits: Visit[], accountNo: (id: string | null) => string): string {
  let out = `Today's Report\nDate: ${dmyShort(date)}\n`
  visits.forEach((v, i) => {
    const no = String(i + 1).padStart(2, '0')
    out += '\n'
    out += `*${no}.Customer Name :*${v.companyName.trim()}\n`
    out += `A/C ID : ${accountNo(v.companyId)}\n`
    out += `Type of Customer : ${v.customerType}\n`
    out += `Type of Visit/Stage : ${v.visitStage.trim()}\n`
    out += `Visit Status : ${v.status || 'Visited'}\n`
    out += `Meeting time : ${v.meetingTime.trim()}\n`
    out += `Contact Person Name : ${v.contactName.trim()}\n`
    out += `Department : ${v.department.trim()}\n`
    out += `Designation : ${v.designation.trim()}\n`
    out += `Contact No : ${v.contactPhone.trim()}\n`
    out += `Email ID : ${v.contactEmail.trim()}\n`
    out += `Consultant/Project Name: ${v.consultant.trim()}\n`
    out += `Feedback : ${v.feedback.trim()}\n`
    out += `Next Action : ${v.nextAction.trim()}\n`
    out += `Next Follow-up Date : ${v.nextDate.trim()}\n`
  })
  return out.trimEnd()
}
